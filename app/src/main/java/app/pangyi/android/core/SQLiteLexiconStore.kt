package app.pangyi.android.core

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.Dispatchers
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
    private var ruZhDb: SQLiteDatabase? = null
    private var zhRuDb: SQLiteDatabase? = null
    private var ruZhCount: Int = 0
    private var zhRuCount: Int = 0
    private var initialized: Boolean = false

    companion object {
        private const val ASSET_DIR = "lexicon"
        private const val RU_ZH_FILE = "pangyi-ru-210k-v2.sqlite"
        private const val ZH_RU_FILE = "pangyi-zh-ru-v2.sqlite"
    }

    suspend fun initialize(): LexiconStatus = withContext(Dispatchers.IO) {
        if (!initialized) {
            val outDir = File(context.filesDir, "lexicon").apply { mkdirs() }
            val ruZhFile = extractAssetIfPresent(RU_ZH_FILE, File(outDir, RU_ZH_FILE))
            val zhRuFile = extractAssetIfPresent(ZH_RU_FILE, File(outDir, ZH_RU_FILE))

            if (ruZhFile != null && ruZhFile.exists()) {
                ruZhDb = runCatching {
                    SQLiteDatabase.openDatabase(ruZhFile.path, null, SQLiteDatabase.OPEN_READONLY)
                }.getOrNull()
                ruZhCount = ruZhDb?.let { readEntryCount(it) } ?: 0
            }

            if (zhRuFile != null && zhRuFile.exists()) {
                zhRuDb = runCatching {
                    SQLiteDatabase.openDatabase(zhRuFile.path, null, SQLiteDatabase.OPEN_READONLY)
                }.getOrNull()
                zhRuCount = zhRuDb?.let { readEntryCount(it) } ?: 0
            }
            initialized = true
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

        if (isRussian) {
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
        } else {
            val zhPattern = "%${trimmed.lowercase()}%"
            zhRuDb?.let { db ->
                appendAll(
                    queryEntries(
                        db,
                        "SELECT id, lemma, stress, gloss, examples_json FROM entries WHERE norm_gloss LIKE ? LIMIT ?",
                        arrayOf(zhPattern, maxResults.toString()),
                        "9.8万汉俄词库"
                    )
                )
            }
            if (results.size < maxResults) {
                ruZhDb?.let { db ->
                    appendAll(
                        queryEntries(
                            db,
                            "SELECT id, lemma, stress, gloss, examples_json FROM entries WHERE norm_gloss LIKE ? LIMIT ?",
                            arrayOf(zhPattern, (maxResults - results.size).toString()),
                            "21万俄汉词库"
                        )
                    )
                }
            }
        }

        // Instant fallback to bundled 4,500 core-lexicon.json entries
        if (results.size < maxResults) {
            val key = RussianTextProcessor.normalizedSearchKey(trimmed)
            val lower = trimmed.lowercase()
            val fallbackMatches = coreFallback()
                .asSequence()
                .filter { entry ->
                    if (isRussian) {
                        val normLemma = RussianTextProcessor.normalizedSearchKey(entry.lemma)
                        normLemma == key || normLemma.startsWith(key)
                    } else {
                        entry.gloss.lowercase().contains(lower)
                    }
                }
                .take(maxResults - results.size)
                .map { entry ->
                    Lexeme(
                        id = entry.id,
                        lemma = entry.lemma,
                        stress = entry.stress.ifBlank { entry.lemma },
                        gloss = entry.gloss,
                        source = "核心内置词库"
                    )
                }
                .toList()
            appendAll(fallbackMatches)
        }

        results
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
                    val gloss = cursor.getString(3) ?: ""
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

        val tmp = File(target.parentFile, "$fileName.tmp")
        return runCatching {
            context.assets.open(assetPath).use { input ->
                tmp.outputStream().use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            }
            if (target.exists()) target.delete()
            tmp.renameTo(target)
            target
        }.getOrNull()
    }

    fun close() {
        runCatching { ruZhDb?.close() }
        runCatching { zhRuDb?.close() }
    }
}
