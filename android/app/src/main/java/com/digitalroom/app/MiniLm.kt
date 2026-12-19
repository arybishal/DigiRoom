package com.digitalroom.app

import android.content.Context
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.LongBuffer
import java.security.MessageDigest
import java.text.Normalizer
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

// =====================================================================
// MiniLM local semantic embeddings for the plagiarism / originality
// check (downloadable on demand, same pattern as the BG Remover models
// in BgModels.kt — nothing is bundled in the APK).
//
// Model: all-MiniLM-L6-v2, ONNX conversion by Xenova of
// sentence-transformers/all-MiniLM-L6-v2, Apache-2.0. Quantized graph
// onnx/model_quantized.onnx = 22,972,370 bytes (~21.9 MiB) plus the
// BERT uncased vocab.txt (~231.5 KB) from the same repo, pinned to
// revision 751bff37182d3f1213fa05d7196b954e230abad9 so the download is
// reproducible; the model file is SHA-256 verified after download.
// Inference is 100% on-device via the already-bundled ONNX Runtime:
// WordPiece tokenize -> transformer -> attention-masked mean pooling ->
// L2 normalize -> 384-dim sentence embedding, compared by cosine.
//
// HONESTY: this compares meaning ONLY against the user's own saved
// drafts/posts on this phone. It is not a web/Google plagiarism
// database and the UI labels it that way wherever a score is shown.
// =====================================================================

const val MINILM_MODEL_URL =
    "https://huggingface.co/Xenova/all-MiniLM-L6-v2/resolve/" +
        "751bff37182d3f1213fa05d7196b954e230abad9/onnx/model_quantized.onnx"
const val MINILM_VOCAB_URL =
    "https://huggingface.co/Xenova/all-MiniLM-L6-v2/resolve/" +
        "751bff37182d3f1213fa05d7196b954e230abad9/vocab.txt"
const val MINILM_MODEL_BYTES = 22_972_370L
const val MINILM_VOCAB_BYTES = 231_508L
const val MINILM_SIZE_LABEL = "~23 MB"
const val MINILM_LICENSE = "Apache 2.0"
const val MINILM_MODEL_SHA256 =
    "afdb6f1a0e45b715d0bb9b11772f032c399babd23bfc31fed1c170afc848bdb1"
const val MINILM_EMBED_DIM = 384
const val MINILM_MAX_TOKENS = 256          // sentence-transformers max_seq_length
const val MINILM_BATCH = 16

/** Sentence is semantically flagged at/above this cosine vs an own-content sentence. */
const val SEMANTIC_FLAG_COSINE = 0.75f
/** Warn when more than this % of checked sentences are semantically flagged. */
const val SEMANTIC_WARN_PERCENT = 30
/** Inference caps so a huge library cannot hang the check (truncation is reported). */
const val SEMANTIC_MAX_CHECKED_UNITS = 160
const val SEMANTIC_MAX_SOURCE_UNITS = 500

// ---------- App-private storage / download / cache ----------

fun miniLmDir(context: Context): File = File(context.filesDir, "minilm").apply { mkdirs() }
fun miniLmModelFile(context: Context): File = File(miniLmDir(context), "model_quantized.onnx")
fun miniLmVocabFile(context: Context): File = File(miniLmDir(context), "vocab.txt")

/** Both files present at plausible sizes. (Model bytes are hash-verified at download.) */
fun miniLmDownloaded(context: Context): Boolean {
    val model = miniLmModelFile(context)
    val vocab = miniLmVocabFile(context)
    return model.exists() && model.length() > MINILM_MODEL_BYTES * 0.9 &&
        vocab.exists() && vocab.length() > 200_000L
}

fun miniLmCacheBytes(context: Context): Long =
    listOf(miniLmModelFile(context), miniLmVocabFile(context))
        .sumOf { if (it.exists()) it.length() else 0L }

fun deleteMiniLm(context: Context) {
    MiniLmEngine.invalidate()
    miniLmDir(context).listFiles()?.forEach { it.delete() }
}

private fun sha256Hex(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buf = ByteArray(128 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            digest.update(buf, 0, n)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

private fun downloadToPart(url: String, part: File, expectedBytes: Long,
                           onProgress: (Float) -> Unit) {
    var conn: HttpURLConnection? = null
    try {
        conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 30_000; readTimeout = 60_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "DigitalRoom-Android")
        }
        if (conn.responseCode !in 200..299)
            throw IllegalStateException(
                "Download failed (HTTP ${conn.responseCode}). Check your connection and try again.")
        val total = conn.contentLengthLong.takeIf { it > 0 } ?: expectedBytes
        conn.inputStream.use { input ->
            part.outputStream().use { output ->
                val buf = ByteArray(128 * 1024)
                var done = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    output.write(buf, 0, n); done += n
                    onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                }
            }
        }
    } finally {
        conn?.disconnect()
    }
}

/**
 * Blocking download of model + vocab with overall progress 0f..1f and a
 * stage label; call on the IO dispatcher. Files land in app-private
 * storage via .part files, so an interrupted download never counts as
 * downloaded. The model is SHA-256 verified against the pinned revision.
 */
fun downloadMiniLm(context: Context, onProgress: (Float, String) -> Unit) {
    val modelTarget = miniLmModelFile(context)
    val vocabTarget = miniLmVocabFile(context)
    val modelPart = File(modelTarget.parentFile, "model_quantized.onnx.part")
    val vocabPart = File(vocabTarget.parentFile, "vocab.txt.part")
    try {
        onProgress(0f, "Downloading MiniLM model ($MINILM_SIZE_LABEL)…")
        downloadToPart(MINILM_MODEL_URL, modelPart, MINILM_MODEL_BYTES) { p ->
            onProgress(p * 0.98f, "Downloading MiniLM model ($MINILM_SIZE_LABEL)…")
        }
        if (modelPart.length() < MINILM_MODEL_BYTES * 0.9)
            throw IllegalStateException(
                "Download incomplete (${formatMb(modelPart.length())} of $MINILM_SIZE_LABEL). " +
                    "Try again on a stable connection.")
        onProgress(0.98f, "Verifying model…")
        if (sha256Hex(modelPart) != MINILM_MODEL_SHA256)
            throw IllegalStateException(
                "Downloaded model failed its integrity check and was discarded. Try again.")
        onProgress(0.99f, "Downloading tokenizer vocabulary…")
        downloadToPart(MINILM_VOCAB_URL, vocabPart, MINILM_VOCAB_BYTES) { }
        // Validate the vocab before anything becomes "downloaded".
        val vocabLines = vocabPart.readLines()
        if (vocabLines.size < 30_000 || "[CLS]" !in vocabLines || "[SEP]" !in vocabLines ||
            "[UNK]" !in vocabLines)
            throw IllegalStateException(
                "Downloaded vocabulary looks incomplete and was discarded. Try again.")
        MiniLmEngine.invalidate()
        if (modelTarget.exists()) modelTarget.delete()
        if (!modelPart.renameTo(modelTarget))
            throw IllegalStateException("Could not save the model file.")
        if (vocabTarget.exists()) vocabTarget.delete()
        if (!vocabPart.renameTo(vocabTarget))
            throw IllegalStateException("Could not save the vocabulary file.")
        onProgress(1f, "Done")
    } catch (e: Exception) {
        modelPart.delete(); vocabPart.delete()
        throw e
    }
}

// ---------- WordPiece tokenizer (BERT uncased, pure Kotlin) ----------

/**
 * BERT basic tokenization + WordPiece, matching the uncased tokenizer
 * shipped with all-MiniLM-L6-v2: lowercase, strip accents, split
 * punctuation into its own tokens, greedy longest-match subwords with
 * "##" continuations, [UNK] for words with no full segmentation.
 */
class WordPieceTokenizer(vocab: List<String>) {
    private val tokenToId: Map<String, Int> =
        vocab.mapIndexed { id, token -> token to id }.toMap()

    val unkId: Int = tokenToId["[UNK]"] ?: error("vocab is missing [UNK]")
    val clsId: Int = tokenToId["[CLS]"] ?: error("vocab is missing [CLS]")
    val sepId: Int = tokenToId["[SEP]"] ?: error("vocab is missing [SEP]")
    val padId: Int = tokenToId["[PAD]"] ?: 0

    fun idOf(token: String): Int? = tokenToId[token]

    /** Basic tokens: cleaned, lowercased, accent-stripped, punctuation split. */
    fun basicTokenize(text: String): List<String> {
        val out = mutableListOf<String>()
        val current = StringBuilder()
        fun flush() {
            if (current.isNotEmpty()) { out += current.toString(); current.clear() }
        }
        for (ch in stripAccents(text.lowercase())) {
            when {
                ch.isWhitespace() || ch.isISOControl() -> flush()
                isBertPunctuation(ch) -> { flush(); out += ch.toString() }
                else -> current.append(ch)
            }
        }
        flush()
        return out
    }

    /** WordPiece subwords for one basic token ([UNK] if it cannot be segmented). */
    fun wordPiece(token: String): List<String> {
        if (token.length > 100) return listOf("[UNK]")
        val pieces = mutableListOf<String>()
        var start = 0
        while (start < token.length) {
            var end = token.length
            var found: String? = null
            while (start < end) {
                val candidate = (if (start > 0) "##" else "") + token.substring(start, end)
                if (candidate in tokenToId) { found = candidate; break }
                end--
            }
            if (found == null) return listOf("[UNK]")
            pieces += found
            start = end
        }
        return pieces
    }

    /** Full subword token list (no special tokens). */
    fun tokenize(text: String): List<String> =
        basicTokenize(text).flatMap { wordPiece(it) }

    data class Encoding(val inputIds: LongArray, val attentionMask: LongArray,
                        val tokenTypeIds: LongArray)

    /** [CLS] … [SEP], truncated to [maxLength] tokens in total. */
    fun encode(text: String, maxLength: Int = MINILM_MAX_TOKENS): Encoding {
        val body = tokenize(text).take((maxLength - 2).coerceAtLeast(0))
        val ids = LongArray(body.size + 2)
        ids[0] = clsId.toLong()
        body.forEachIndexed { i, token -> ids[i + 1] = (tokenToId[token] ?: unkId).toLong() }
        ids[ids.lastIndex] = sepId.toLong()
        return Encoding(ids, LongArray(ids.size) { 1L }, LongArray(ids.size))
    }

    companion object {
        fun fromVocabText(vocabText: String): WordPieceTokenizer =
            WordPieceTokenizer(vocabText.lines().map { it.trim() }.filter { it.isNotEmpty() })

        fun stripAccents(text: String): String =
            Normalizer.normalize(text, Normalizer.Form.NFD)
                .replace(Regex("\\p{Mn}+"), "")

        fun isBertPunctuation(ch: Char): Boolean {
            val code = ch.code
            if (code in 33..47 || code in 58..64 || code in 91..96 || code in 123..126)
                return true
            return Character.getType(ch).toByte() in PUNCTUATION_TYPES
        }

        private val PUNCTUATION_TYPES = setOf(
            Character.CONNECTOR_PUNCTUATION, Character.DASH_PUNCTUATION,
            Character.START_PUNCTUATION, Character.END_PUNCTUATION,
            Character.INITIAL_QUOTE_PUNCTUATION, Character.FINAL_QUOTE_PUNCTUATION,
            Character.OTHER_PUNCTUATION)
    }
}

// ---------- Embedding math (pure, unit-tested) ----------

/** Attention-masked mean pooling over [seqLen] x [dim] token states, then L2 normalize. */
fun meanPoolNormalize(hidden: FloatArray, seqLen: Int, dim: Int,
                      attentionMask: LongArray): FloatArray {
    require(hidden.size >= seqLen * dim) { "hidden state smaller than seqLen*dim" }
    val pooled = FloatArray(dim)
    var count = 0f
    for (t in 0 until seqLen) {
        if (t < attentionMask.size && attentionMask[t] == 0L) continue
        count += 1f
        val base = t * dim
        for (d in 0 until dim) pooled[d] += hidden[base + d]
    }
    if (count > 0f) for (d in 0 until dim) pooled[d] /= count
    return l2Normalize(pooled)
}

fun l2Normalize(v: FloatArray): FloatArray {
    var sum = 0.0
    for (x in v) sum += x.toDouble() * x
    val norm = sqrt(sum).toFloat()
    if (norm <= 0f || norm.isNaN()) return FloatArray(v.size)
    return FloatArray(v.size) { v[it] / norm }
}

/** Cosine similarity in -1..1; 0 when either vector is zero/empty/mismatched. */
fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
    if (a.isEmpty() || a.size != b.size) return 0f
    var dot = 0.0; var na = 0.0; var nb = 0.0
    for (i in a.indices) {
        dot += a[i].toDouble() * b[i]
        na += a[i].toDouble() * a[i]
        nb += b[i].toDouble() * b[i]
    }
    if (na <= 0.0 || nb <= 0.0) return 0f
    return (dot / (sqrt(na) * sqrt(nb))).toFloat().coerceIn(-1f, 1f)
}

// ---------- Chunking long text into embedding units ----------

data class EmbeddingUnit(val displayText: String, val embedText: String)

/**
 * Split [text] into sentence units for embedding. A sentence longer
 * than [maxWords] is cut into overlapping word chunks (all chunks keep
 * the full sentence as display text, so a flag still points at the
 * sentence the user wrote). Short fragments (<2 words) are skipped,
 * matching splitSentences.
 */
fun embeddingUnits(text: String, maxWords: Int = 120, overlapWords: Int = 20): List<EmbeddingUnit> {
    require(maxWords > overlapWords && overlapWords >= 0)
    val out = mutableListOf<EmbeddingUnit>()
    for (sentence in splitSentences(text)) {
        val words = sentence.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.size <= maxWords) {
            out += EmbeddingUnit(sentence, sentence)
        } else {
            var start = 0
            while (start < words.size) {
                val end = minOf(start + maxWords, words.size)
                out += EmbeddingUnit(sentence, words.subList(start, end).joinToString(" "))
                if (end == words.size) break
                start = end - overlapWords
            }
        }
    }
    return out
}

/** Pack plain text into <=[maxWords]-word chunks (used for source text). */
fun chunkTextForEmbedding(text: String, maxWords: Int = 120, overlapWords: Int = 20): List<String> =
    embeddingUnits(text, maxWords, overlapWords).map { it.embedText }

// ---------- ONNX embedder (cached session) ----------

/**
 * Holds the application context so the shared plagiarism engine (also
 * called from the Article Writer, whose call site has no Context) can
 * find the downloaded model. Registered from the plagiarism UI, which
 * is on screen before any check runs. Explicit Context parameters
 * always win over the registered one.
 */
object MiniLmEngine {
    @Volatile private var appContext: Context? = null
    @Volatile private var cached: MiniLmEmbedder? = null
    @Volatile private var cachedStamp: String = ""

    fun registerContext(context: Context) { appContext = context.applicationContext }
    fun registeredContext(): Context? = appContext

    @Synchronized
    fun embedder(context: Context): MiniLmEmbedder {
        val model = miniLmModelFile(context)
        val stamp = "${model.absolutePath}:${model.length()}:${model.lastModified()}"
        val existing = cached
        if (existing != null && cachedStamp == stamp) return existing
        existing?.close()
        val created = MiniLmEmbedder(model, miniLmVocabFile(context))
        cached = created; cachedStamp = stamp
        return created
    }

    @Synchronized
    fun invalidate() {
        cached?.close(); cached = null; cachedStamp = ""
    }
}

class MiniLmEmbedder(modelFile: File, vocabFile: File) : AutoCloseable {
    private val tokenizer = WordPieceTokenizer.fromVocabText(vocabFile.readText())
    private val env: OrtEnvironment = OrtEnvironment.getEnvironment()
    private val session: OrtSession

    init {
        val options = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(max(2, Runtime.getRuntime().availableProcessors() / 2))
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
        }
        session = env.createSession(modelFile.absolutePath, options)
    }

    /** Embed each text to a normalized 384-dim vector. Blocking — call off the main thread. */
    @Synchronized
    fun embed(texts: List<String>): List<FloatArray> {
        if (texts.isEmpty()) return emptyList()
        val out = ArrayList<FloatArray>(texts.size)
        for (batchStart in texts.indices step MINILM_BATCH) {
            val batch = texts.subList(batchStart, minOf(batchStart + MINILM_BATCH, texts.size))
            out += embedBatch(batch)
        }
        return out
    }

    private fun embedBatch(batch: List<String>): List<FloatArray> {
        val encodings = batch.map { tokenizer.encode(it) }
        val seqLen = encodings.maxOf { it.inputIds.size }
        val batchSize = batch.size
        fun padded(pick: (WordPieceTokenizer.Encoding) -> LongArray, padValue: Long): LongArray {
            val flat = LongArray(batchSize * seqLen) { padValue }
            encodings.forEachIndexed { row, enc ->
                pick(enc).copyInto(flat, row * seqLen)
            }
            return flat
        }
        val shape = longArrayOf(batchSize.toLong(), seqLen.toLong())
        val tensors = mutableListOf<OnnxTensor>()
        try {
            val inputs = mutableMapOf<String, OnnxTensor>()
            fun addInput(name: String, data: LongArray) {
                if (name in session.inputNames) {
                    val tensor = OnnxTensor.createTensor(env, LongBuffer.wrap(data), shape)
                    tensors += tensor; inputs[name] = tensor
                }
            }
            addInput("input_ids", padded({ it.inputIds }, tokenizer.padId.toLong()))
            addInput("attention_mask", padded({ it.attentionMask }, 0L))
            addInput("token_type_ids", padded({ it.tokenTypeIds }, 0L))
            if ("input_ids" !in inputs)
                throw IllegalStateException("MiniLM model has no input_ids input — unexpected model file.")
            session.run(inputs).use { result ->
                val outTensor = result[0] as OnnxTensor
                val outShape = outTensor.info.shape
                val fb = outTensor.floatBuffer
                return when (outShape.size) {
                    // last_hidden_state [batch, seq, dim] -> masked mean pool + normalize
                    3 -> {
                        val dim = outShape[2].toInt()
                        (0 until batchSize).map { row ->
                            val hidden = FloatArray(seqLen * dim)
                            fb.position(row * seqLen * dim)
                            fb.get(hidden)
                            meanPoolNormalize(hidden, seqLen, dim, encodings[row].attentionMask)
                        }
                    }
                    // Already-pooled sentence embeddings [batch, dim]
                    2 -> {
                        val dim = outShape[1].toInt()
                        (0 until batchSize).map { row ->
                            val vec = FloatArray(dim)
                            fb.position(row * dim)
                            fb.get(vec)
                            l2Normalize(vec)
                        }
                    }
                    else -> throw IllegalStateException(
                        "Unexpected MiniLM output shape ${outShape.contentToString()}.")
                }
            }
        } finally {
            tensors.forEach { it.close() }
        }
    }

    override fun close() {
        try { session.close() } catch (_: Exception) { /* already closed */ }
    }
}

// ---------- Semantic similarity vs the user's own content (pure core) ----------

data class SemanticSentenceMatch(
    val sentence: String,
    val cosinePercent: Int,
    val sourceTitle: String,
    val sourceKind: String
)

data class SemanticResult(
    /** % of checked sentences whose meaning closely matches an own-content sentence. */
    val percent: Int,
    val flagged: List<SemanticSentenceMatch>,
    val checkedSentences: Int,
    val sourceUnitsCompared: Int,
    val truncated: Boolean
)

/**
 * Sentence-level semantic similarity of [text] against [sources] (the
 * user's own drafts/posts only). [embed] turns texts into normalized
 * vectors — the real MiniLM embedder in the app, a fake in unit tests.
 * A sentence is flagged when its best cosine vs any source sentence
 * chunk reaches [SEMANTIC_FLAG_COSINE]; the score is the share of
 * checked sentences flagged, so paraphrased reuse counts even when no
 * exact phrase survives.
 */
fun analyzeSemantic(
    text: String,
    sources: List<PlagiarismSource>,
    embed: (List<String>) -> List<FloatArray>
): SemanticResult {
    val checkedAll = embeddingUnits(text)
    val sourceAll = sources.flatMap { src ->
        embeddingUnits(src.text).map { src to it }
    }
    if (checkedAll.isEmpty() || sourceAll.isEmpty())
        return SemanticResult(0, emptyList(), 0, 0, truncated = false)
    val truncated = checkedAll.size > SEMANTIC_MAX_CHECKED_UNITS ||
        sourceAll.size > SEMANTIC_MAX_SOURCE_UNITS
    val checked = checkedAll.take(SEMANTIC_MAX_CHECKED_UNITS)
    val sourceUnits = sourceAll.take(SEMANTIC_MAX_SOURCE_UNITS)

    val vectors = embed(checked.map { it.embedText } + sourceUnits.map { it.second.embedText })
    require(vectors.size == checked.size + sourceUnits.size) {
        "embedder returned ${vectors.size} vectors for ${checked.size + sourceUnits.size} texts"
    }
    val checkedVecs = vectors.subList(0, checked.size)
    val sourceVecs = vectors.subList(checked.size, vectors.size)

    // Best match per checked sentence (a long sentence has several chunks).
    val bestBySentence = LinkedHashMap<String, SemanticSentenceMatch>()
    checked.forEachIndexed { i, unit ->
        var bestCos = -1f
        var bestSource: PlagiarismSource? = null
        sourceVecs.forEachIndexed { j, sourceVec ->
            val cos = cosineSimilarity(checkedVecs[i], sourceVec)
            if (cos > bestCos) { bestCos = cos; bestSource = sourceUnits[j].first }
        }
        val src = bestSource ?: return@forEachIndexed
        val match = SemanticSentenceMatch(
            unit.displayText, (bestCos * 100).roundToInt().coerceIn(0, 100),
            src.title, src.kind)
        val previous = bestBySentence[unit.displayText]
        if (previous == null || match.cosinePercent > previous.cosinePercent)
            bestBySentence[unit.displayText] = match
    }
    val flagged = bestBySentence.values
        .filter { it.cosinePercent >= (SEMANTIC_FLAG_COSINE * 100).roundToInt() }
    val percent = if (bestBySentence.isEmpty()) 0
        else (flagged.size * 100.0 / bestBySentence.size).roundToInt()
    return SemanticResult(percent, flagged, bestBySentence.size,
        sourceUnits.size, truncated)
}

// ---------- Manage / download UI (Plagiarism Checker) ----------

@Composable
fun MiniLmModelCard(toast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var refreshKey by remember { mutableStateOf(0) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    var stage by remember { mutableStateOf("") }
    var showCache by remember { mutableStateOf(false) }
    val downloaded = remember(refreshKey, downloading) { miniLmDownloaded(context) }
    val cacheBytes = remember(refreshKey, downloading) { miniLmCacheBytes(context) }

    SideEffect { MiniLmEngine.registerContext(context) }

    CardBox(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Semantic paraphrase check (MiniLM)", fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp, color = Ink)
                Text("Optional on-device model that also catches reworded copying of your " +
                    "own drafts/posts — not just exact phrases. Runs 100% locally, " +
                    "works offline after download. It still does not search the web.",
                    color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
            }
            Text(if (showCache) "Hide Cache" else "Manage Cache", color = Ink,
                fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                modifier = Modifier.clip(RoundedCornerShape(50))
                    .border(1.dp, Color(0xFFE5E7EB), RoundedCornerShape(50))
                    .clickable { showCache = !showCache }
                    .padding(horizontal = 12.dp, vertical = 8.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text("all-MiniLM-L6-v2 quantized · $MINILM_SIZE_LABEL · $MINILM_LICENSE · " +
            "from Hugging Face (Xenova)", color = Muted, fontSize = 12.sp)
        when {
            downloading -> {
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(progress = { progress }, color = Accent,
                    trackColor = Hairline, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Text("${stage.ifBlank { "Downloading…" }} ${(progress * 100).toInt()}% — keep the app open.",
                    color = Muted, fontSize = 12.sp)
            }
            downloaded -> {
                Spacer(Modifier.height(10.dp))
                Text("Downloaded — semantic score is included in every check " +
                    "(here and in the Article Writer).",
                    color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    lineHeight = 18.sp)
            }
            else -> {
                Spacer(Modifier.height(12.dp))
                PillButton("Download MiniLM ($MINILM_SIZE_LABEL)", Modifier.fillMaxWidth()) {
                    if (!downloading) {
                        downloading = true; progress = 0f; stage = ""
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    downloadMiniLm(context) { p, label ->
                                        scope.launch { progress = p; stage = label }
                                    }
                                }
                                toast("MiniLM downloaded — semantic check is on")
                            } catch (e: Exception) {
                                toast(e.message ?: "MiniLM download failed — try again")
                            }
                            downloading = false; refreshKey++
                        }
                    }
                }
            }
        }
        if (showCache) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("On device: ${formatMb(cacheBytes)} of app storage. " +
                    "Deleting frees space; checks fall back to exact-phrase matching " +
                    "and you can download again anytime.",
                    color = Muted, fontSize = 12.sp, lineHeight = 17.sp,
                    modifier = Modifier.weight(1f))
                if (downloaded && !downloading) {
                    Spacer(Modifier.width(10.dp))
                    PillButton("Delete", Modifier, dark = false) {
                        scope.launch {
                            withContext(Dispatchers.IO) { deleteMiniLm(context) }
                            refreshKey++
                            toast("MiniLM deleted — exact-phrase check only")
                        }
                    }
                }
            }
        }
    }
}
