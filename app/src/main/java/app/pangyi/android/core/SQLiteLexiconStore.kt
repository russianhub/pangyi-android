package app.pangyi.android.core

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Native Android SQLite read-only dictionary engine.
 * Reads the exact same prebuilt 210K RU->ZH and 98K ZH->RU SQLite packs as pangyi-ios,
 * with automatic fallback to bundled 4,500-entry core-lexicon.json when packs are not present.
 */
class SQLiteLexiconStore(
    private val context: Context,
    private val coreFallback: () -> List<CoreLexiconEntry>
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val initMutex = Mutex()
    @Volatile private var ruZhDb: SQLiteDatabase? = null
    @Volatile private var zhRuDb: SQLiteDatabase? = null
    @Volatile private var ruZhCount: Int = 0
    @Volatile private var zhRuCount: Int = 0
    @Volatile private var initialized: Boolean = false

    companion object {
        private const val ASSET_DIR = "lexicon"
        private const val RU_ZH_FILE = "pangyi-ru-210k-v2.sqlite"
        private const val ZH_RU_FILE = "pangyi-zh-ru-v2.sqlite"

        private val RAW_MARKUP_REGEX = Regex("""#::?(\d+\))""")
        private val POS_PREFIX_REGEX = Regex(
            """^(名词|动词|形容词|副词|感叹词|代词|介词|连词|数词|前置词|助词|短形|形|名|动|副)(\s*[·•・]\s*|\s+)"""
        )
        private val SEGMENT_SPLIT_REGEX = Regex("""[;；,，、。!！?？/\n]+""")
        private val PAREN_STRIP_REGEX = Regex("""[（(][^）)]*[）)]""")

        /**
         * Cleans raw legacy dictionary markers such as `#:2)` or `#::2)` into clean readable text.
         */
        fun cleanGloss(raw: String): String {
            return raw
                .replace(RAW_MARKUP_REGEX, " $1 ")
                .replace("#::", " ")
                .replace("#:", " ")
                .replace(Regex("""\s{2,}"""), " ")
                .trim()
        }

        /**
         * Scores and ranks Chinese-to-Russian search candidates so exact & standalone gloss matches
         * (e.g. `приве́т` / `здра́вствуй` for "你好") ALWAYS rank above buried example-sentence hits
         * (e.g. `вдуматься` containing "你好好想一想").
         */
        fun rankChineseCandidates(query: String, candidates: List<Lexeme>): List<Lexeme> {
            val q = query.trim().lowercase()
            if (q.isEmpty() || candidates.isEmpty()) return candidates

            fun stripPosAndParens(gloss: String): String {
                var s = cleanGloss(gloss).lowercase()
                repeat(2) {
                    s = s.replace(POS_PREFIX_REGEX, "").trim()
                }
                return s
            }

            fun score(lexeme: Lexeme): Int {
                val cleaned = stripPosAndParens(lexeme.gloss)
                val beforeExample = cleaned.substringBefore("~").trim()
                val withoutParens = beforeExample.replace(PAREN_STRIP_REGEX, "").trim()

                // 1. Exact full gloss match (e.g. "你好")
                if (withoutParens == q || beforeExample == q) return 1000

                // 2. Exact standalone sense segment match (e.g. "你好; 再见" or "嗨！你好！")
                val segments = beforeExample.split(SEGMENT_SPLIT_REGEX)
                    .map { it.replace(PAREN_STRIP_REGEX, "").trim() }
                    .filter { it.isNotEmpty() }

                val exactSegIdx = segments.indexOfFirst { it == q }
                if (exactSegIdx == 0) return 920
                if (exactSegIdx > 0) return 840 - exactSegIdx.coerceAtMost(6) * 10

                // 3. First sense segment starts with q (e.g. "你好吗")
                val prefixSegIdx = segments.indexOfFirst { it.startsWith(q) }
                if (prefixSegIdx == 0) return 720
                if (prefixSegIdx > 0) return 640

                // 4. Contained in primary gloss (before `~` examples) vs only inside example sentence
                val idxPrimary = beforeExample.indexOf(q)
                if (idxPrimary >= 0) {
                    val afterIdx = idxPrimary + q.length
                    val nextChar = beforeExample.getOrNull(afterIdx)
                    // Penalize accidental cross-word overlap like "你好好想一想"
                    val isCjkGlue = nextChar != null && Character.UnicodeScript.of(nextChar.code) == Character.UnicodeScript.HAN
                    return if (isCjkGlue) 380 else 520
                }

                // 5. Only appears inside an example sentence after `~`
                return 120
            }

            return candidates.sortedWith(
                compareByDescending<Lexeme> { score(it) }
                    .thenBy { cleanGloss(it.gloss).length }
                    .thenBy { it.lemma.length }
                    .thenByDescending { if (it.stress.contains('\u0301')) 1 else 0 }
            )
        }
    }

    suspend fun initialize(): LexiconStatus = withContext(Dispatchers.IO) {
        if (!initialized) {
            initMutex.withLock {
                if (!initialized) {
                    val outDir = File(context.filesDir, "lexicon").apply { mkdirs() }
                    val ruZhFile = extractAssetIfPresent(RU_ZH_FILE, File(outDir, RU_ZH_FILE))
                    val zhRuFile = extractAssetIfPresent(ZH_RU_FILE, File(outDir, ZH_RU_FILE))

                    if (ruZhFile != null && ruZhFile.exists()) {
                        runCatching { ruZhDb?.close() }
                        ruZhDb = runCatching {
                            SQLiteDatabase.openDatabase(ruZhFile.path, null, SQLiteDatabase.OPEN_READONLY)
                        }.getOrNull()
                        ruZhCount = ruZhDb?.let { readEntryCount(it) } ?: 0
                    }

                    if (zhRuFile != null && zhRuFile.exists()) {
                        runCatching { zhRuDb?.close() }
                        zhRuDb = runCatching {
                            SQLiteDatabase.openDatabase(zhRuFile.path, null, SQLiteDatabase.OPEN_READONLY)
                        }.getOrNull()
                        zhRuCount = zhRuDb?.let { readEntryCount(it) } ?: 0
                    }
                    initialized = true
                }
            }
        }
        status()
    }

    fun status(): LexiconStatus = LexiconStatus(
        ruZhReady = ruZhDb != null && ruZhCount > 0,
        zhRuReady = zhRuDb != null && zhRuCount > 0,
        ruZhEntryCount = ruZhCount,
        zhRuEntryCount = zhRuCount,
        coreFallbackCount = coreFallback().size
    )

    suspend fun search(query: String, maxResults: Int = 30): List<Lexeme> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        if (!initialized) initialize()

        val isRussian = RussianTextProcessor.containsCyrillic(trimmed)

        if (isRussian) {
            val results = mutableListOf<Lexeme>()
            val seenIds = HashSet<String>()
            fun appendAll(items: List<Lexeme>) {
                for (item in items) {
                    if (seenIds.add(item.id)) {
                        results.add(item)
                        if (results.size >= maxResults) break
                    }
                }
            }

            val key = RussianTextProcessor.normalizedSearchKey(trimmed)
            ruZhDb?.let { db ->
                appendAll(
                    queryEntries(
                        db,
                        "SELECT id, lemma, stress, gloss, examples_json FROM entries WHERE norm_lemma = ? LIMIT ?",
                        arrayOf(key, maxResults.toString()),
                        "21万俄汉词库"
                    )
                )
                if (results.size < maxResults) {
                    appendAll(
                        queryEntries(
                            db,
                            "SELECT DISTINCT e.id, e.lemma, e.stress, e.gloss, e.examples_json " +
                                "FROM forms f JOIN entries e ON e.id = f.entry_id " +
                                "WHERE f.norm_form = ? LIMIT ?",
                            arrayOf(key, (maxResults - results.size).toString()),
                            "21万俄汉词库 · 词形反查"
                        )
                    )
                }
                if (results.size < maxResults) {
                    appendAll(
                        queryEntries(
                            db,
                            "SELECT id, lemma, stress, gloss, examples_json FROM entries WHERE norm_lemma LIKE ? LIMIT ?",
                            arrayOf("$key%", (maxResults - results.size).toString()),
                            "21万俄汉词库"
                        )
                    )
                }
            }

            if (results.size < maxResults) {
                val fallbackMatches = coreFallback()
                    .asSequence()
                    .filter { entry ->
                        val normLemma = RussianTextProcessor.normalizedSearchKey(entry.lemma)
                        normLemma == key || normLemma.startsWith(key)
                    }
                    .take(maxResults - results.size)
                    .map { entry ->
                        Lexeme(
                            id = entry.id,
                            lemma = entry.lemma,
                            stress = entry.stress.ifBlank { entry.lemma },
                            gloss = cleanGloss(entry.gloss),
                            source = "核心内置词库"
                        )
                    }
                    .toList()
                appendAll(fallbackMatches)
            }
            return@withContext results
        } else {
            // Chinese query: collect a generous candidate pool, then rank exact/standalone glosses first
            val poolLimit = (maxResults * 6).coerceAtLeast(150)
            val lower = trimmed.lowercase()
            val zhPattern = "%$lower%"
            val candidatePool = mutableListOf<Lexeme>()
            val seenLemmas = HashSet<String>()

            fun collectUnique(items: List<Lexeme>) {
                for (item in items) {
                    val dedupKey = RussianTextProcessor.normalizedSearchKey(item.lemma)
                    if (seenLemmas.add(dedupKey)) {
                        candidatePool.add(item)
                    }
                }
            }

            // 1. Exact & prefix matches in ZH->RU SQLite first
            zhRuDb?.let { db ->
                collectUnique(
                    queryEntries(
                        db,
                        "SELECT id, lemma, stress, gloss, examples_json FROM entries WHERE norm_gloss = ? OR norm_gloss LIKE ? LIMIT ?",
                        arrayOf(lower, "$lower%", poolLimit.toString()),
                        "9.8万汉俄词库"
                    )
                )
                collectUnique(
                    queryEntries(
                        db,
                        "SELECT id, lemma, stress, gloss, examples_json FROM entries WHERE norm_gloss LIKE ? ORDER BY LENGTH(norm_gloss) ASC LIMIT ?",
                        arrayOf(zhPattern, poolLimit.toString()),
                        "9.8万汉俄词库"
                    )
                )
            }

            // 2. Also pull short-gloss matches from RU->ZH SQLite
            ruZhDb?.let { db ->
                collectUnique(
                    queryEntries(
                        db,
                        "SELECT id, lemma, stress, gloss, examples_json FROM entries WHERE norm_gloss LIKE ? ORDER BY LENGTH(norm_gloss) ASC LIMIT ?",
                        arrayOf(zhPattern, (poolLimit / 2).toString()),
                        "21万俄汉词库"
                    )
                )
            }

            // 3. Include bundled core-lexicon matches
            val coreMatches = coreFallback()
                .asSequence()
                .filter { it.gloss.lowercase().contains(lower) }
                .map { entry ->
                    Lexeme(
                        id = entry.id,
                        lemma = entry.lemma,
                        stress = entry.stress.ifBlank { entry.lemma },
                        gloss = cleanGloss(entry.gloss),
                        source = "核心内置词库"
                    )
                }
                .toList()
            collectUnique(coreMatches)

            return@withContext rankChineseCandidates(trimmed, candidatePool).take(maxResults)
        }
    }

    private fun queryEntries(
        db: SQLiteDatabase,
        sql: String,
        args: Array<String>,
        sourceLabel: String
    ): List<Lexeme> {
        val out = mutableListOf<Lexeme>()
        runCatching {
            db.rawQuery(sql, args).use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getString(0) ?: continue
                    val lemma = cursor.getString(1) ?: ""
                    val stress = cursor.getString(2) ?: lemma
                    val gloss = cleanGloss(cursor.getString(3) ?: "")
                    val examplesRaw = cursor.getString(4)
                    val examples = if (!examplesRaw.isNullOrBlank()) {
                        runCatching { json.decodeFromString<List<LexemeExample>>(examplesRaw) }
                            .getOrDefault(emptyList())
                    } else {
                        emptyList()
                    }
                    out.add(Lexeme(id, lemma, stress, gloss, examples, sourceLabel))
                }
            }
        }
        return out
    }

    suspend fun hydrateForms(entry: Lexeme): Lexeme = withContext(Dispatchers.IO) {
        if (entry.forms.isNotEmpty()) return@withContext entry
        if (!initialized) initialize()
        val db = ruZhDb ?: return@withContext entry
        val hydrated = mutableListOf<WordForm>()
        runCatching {
            db.rawQuery(
                "SELECT form, label FROM forms WHERE entry_id = ? LIMIT 80",
                arrayOf(entry.id)
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val surface = cursor.getString(0)?.takeIf { it.isNotBlank() } ?: continue
                    val label = cursor.getString(1)?.takeIf { it.isNotBlank() } ?: ""
                    hydrated.add(WordForm(surface = surface, label = label))
                }
            }
        }
        if (hydrated.isEmpty()) entry else entry.copy(forms = hydrated)
    }

    private fun readEntryCount(db: SQLiteDatabase): Int {
        return runCatching {
            db.rawQuery("SELECT value FROM meta WHERE key = 'entryCount' LIMIT 1", null).use { c ->
                if (c.moveToFirst()) c.getString(0)?.toIntOrNull() ?: 0 else 0
            }
        }.getOrDefault(0)
    }

    private fun extractAssetIfPresent(fileName: String, target: File): File? {
        val assetPath = "$ASSET_DIR/$fileName"
        val assetList = runCatching { context.assets.list(ASSET_DIR)?.toSet() ?: emptySet() }
            .getOrDefault(emptySet())
        if (fileName !in assetList) return if (target.exists() && target.length() > 0) target else null

        val assetFd = runCatching { context.assets.openFd(assetPath) }.getOrNull()
        val expectedLength = assetFd?.length ?: -1L
        assetFd?.close()

        if (target.exists() && expectedLength > 0 && target.length() == expectedLength) {
            return target
        }

        val tmp = File(target.parentFile, "$fileName.${System.nanoTime()}.tmp")
        return try {
            context.assets.open(assetPath).use { input ->
                tmp.outputStream().use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            }
            if (target.exists() && !target.delete()) {
                // Fallback overwrite if existing file could not be unlinked first
                tmp.copyTo(target, overwrite = true)
            } else if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
            }
            target.takeIf { it.exists() && it.length() > 0 }
        } catch (_: Throwable) {
            null
        } finally {
            if (tmp.exists()) {
                runCatching { tmp.delete() }
            }
        }
    }

    fun close() {
        runCatching { ruZhDb?.close() }
        runCatching { zhRuDb?.close() }
        ruZhDb = null
        zhRuDb = null
        ruZhCount = 0
        zhRuCount = 0
        initialized = false
    }
}
