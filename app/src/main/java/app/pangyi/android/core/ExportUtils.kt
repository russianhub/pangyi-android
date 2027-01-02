package app.pangyi.android.core

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.widget.Toast
import java.io.File
import java.net.URI

/**
 * Android-native sharing, clipboard, Anki TSV / Markdown export, and native A4 PDF generator.
 */
object ExportUtils {

    fun copyText(
        context: Context,
        label: String,
        text: String,
        ru: Boolean = false,
        showToast: Boolean = true
    ): Boolean {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
        val copied = runCatching {
            cm.setPrimaryClip(ClipData.newPlainText(label, text))
        }.isSuccess
        if (copied && showToast) {
            Toast.makeText(context, if (ru) "Скопировано в буфер обмена" else "已复制到剪贴板", Toast.LENGTH_SHORT).show()
        }
        return copied
    }

    fun sanitizePdfFileName(raw: String): String {
        var cleaned = raw.trim().replace(Regex("[^A-Za-z0-9._-]"), "_")
        while (cleaned.contains("..")) {
            cleaned = cleaned.replace("..", "_")
        }
        cleaned = cleaned.trim('.', ' ', '_')
        return cleaned.ifEmpty { "Pangyi_Exam" }.take(64)
    }

    fun isSafeHttpsUrl(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return false
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        val host = uri.host ?: return false
        if (scheme != "https") return false
        if (uri.userInfo != null) return false
        if (!host.contains('.') || host.startsWith('.') || host.endsWith('.')) return false
        return true
    }

    fun openExternalHttpsUrl(context: Context, url: String, ru: Boolean = false): Boolean {
        val trimmed = url.trim()
        if (!isSafeHttpsUrl(trimmed)) {
            Toast.makeText(
                context,
                if (ru) "Небезопасный или неверный HTTPS-адрес" else "无效或不安全的外部网址（仅支持 HTTPS）",
                Toast.LENGTH_SHORT
            ).show()
            return false
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)).apply {
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        val opened = runCatching { context.startActivity(intent) }.isSuccess
        if (!opened) {
            Toast.makeText(
                context,
                if (ru) "Не удалось открыть ссылку — проверьте браузер" else "未检测到可用浏览器，无法打开外部网址",
                Toast.LENGTH_SHORT
            ).show()
        }
        return opened
    }

    fun sharePlainText(context: Context, subject: String, content: String, ru: Boolean = false): Boolean {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, content)
        }
        val chooser = Intent.createChooser(intent, subject).apply {
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        val launched = runCatching {
            context.startActivity(chooser)
        }.isSuccess
        if (!launched) {
            Toast.makeText(
                context,
                if (ru) "Нет доступного приложения для отправки" else "未找到可用的分享应用",
                Toast.LENGTH_SHORT
            ).show()
        }
        return launched
    }

    const val FREE_EXPORT_LIMIT = 20

    fun sliceForTier(vocab: List<SavedVocabItem>, isPro: Boolean): List<SavedVocabItem> =
        if (isPro) vocab else vocab.take(FREE_EXPORT_LIMIT)

    fun buildAnkiTsv(vocab: List<SavedVocabItem>, isPro: Boolean = true): String =
        sliceForTier(vocab, isPro).joinToString("\n") { item ->
            val front = item.stress.ifBlank { item.lemma }.replace("\t", " ").replace("\n", " ").trim()
            val back = item.gloss.replace("\t", " ").replace("\n", " ").trim()
            "$front\t$back"
        }

    private fun csvEscape(raw: String): String {
        var clean = raw.replace("\r\n", " ").replace("\n", " ").replace("\r", " ")
        val firstNonSpace = clean.dropWhile { it == ' ' || it == '\t' }.firstOrNull()
        if (firstNonSpace != null &&
            (firstNonSpace == '=' || firstNonSpace == '+' || firstNonSpace == '-' || firstNonSpace == '@' || clean.startsWith('\t'))
        ) {
            clean = "'$clean"
        }
        return if (clean.contains(",") || clean.contains("\"")) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }

    fun buildVocabCsv(vocab: List<SavedVocabItem>, isPro: Boolean = true): String {
        val slice = sliceForTier(vocab, isPro)
        return buildString {
            append("\uFEFFRussian,Stressed,Chinese,Stage\r\n")
            slice.forEach { item ->
                append(csvEscape(item.lemma))
                append(',')
                append(csvEscape(item.stress.ifBlank { item.lemma }))
                append(',')
                append(csvEscape(item.gloss))
                append(',')
                append(item.stage)
                append("\r\n")
            }
        }
    }

    private fun markdownCellEscape(raw: String): String =
        raw.replace("\r\n", " ").replace("\n", " ").replace("\r", " ").replace("|", "/").trim()

    fun buildVocabMarkdown(vocab: List<SavedVocabItem>, isPro: Boolean = true): String = buildString {
        val slice = sliceForTier(vocab, isPro)
        appendLine("# 旁译俄语 · 生词本导出（共 ${slice.size} 词）")
        appendLine()
        appendLine("| 俄语（含重音） | 中文释义 | 复习阶段 |")
        appendLine("|---|---|---|")
        slice.forEach {
            val stressed = markdownCellEscape(it.stress.ifBlank { it.lemma })
            val gloss = markdownCellEscape(it.gloss)
            appendLine("| $stressed | $gloss | Stage ${it.stage} |")
        }
    }

    fun buildParadigmMarkdown(p: MorphologyParadigm): String = buildString {
        appendLine("# ${p.stressedLemma.ifBlank { p.lemma }}（${p.meaningZh}）变格变位全表")
        p.stressPatternZh?.let { appendLine("\n> 重音规律：$it\n") }
        p.groups.forEach { g ->
            appendLine("## ${g.titleZh}")
            appendLine("| 项 | 单数/主形式 | 复数/次形式 |")
            appendLine("|---|---|---|")
            g.rows.forEach { r ->
                appendLine("| ${r.labelZh} | ${r.primaryForm} | ${r.secondaryForm ?: "—"} |")
            }
            appendLine()
        }
    }

    /**
     * Generates a genuine A4 (595x842 pt) PDF file for Russian Gaokao/TEM-4 exam questions
     * directly in app cache/exports and returns the saved File path.
     */
    fun exportExamPaperToA4Pdf(
        context: Context,
        title: String,
        questions: List<ExamQuestion>
    ): File {
        val doc = PdfDocument()
        try {
            val pageWidth = 595
            val pageHeight = 842
            val margin = 42f
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 15f
                isFakeBoldText = true
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.DKGRAY
                textSize = 11f
            }

            var pageNum = 1
            var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
            var page = doc.startPage(pageInfo)
            var canvas = page.canvas
            var y = 52f

            canvas.drawText(title, margin, y, titlePaint)
            y += 24f

            fun ensureSpace(needed: Float) {
                if (y + needed > pageHeight - 48f) {
                    doc.finishPage(page)
                    pageNum++
                    pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                    page = doc.startPage(pageInfo)
                    canvas = page.canvas
                    y = 48f
                }
            }

            questions.forEachIndexed { idx, q ->
                ensureSpace(90f)
                canvas.drawText("${idx + 1}. [${q.year} ${q.examType}] ${q.promptZh}", margin, y, titlePaint.apply { textSize = 11.5f })
                y += 16f
                if (q.promptRu.isNotBlank()) {
                    canvas.drawText(q.promptRu.take(78), margin + 12f, y, bodyPaint)
                    y += 15f
                }
                q.options.forEachIndexed { oIdx, opt ->
                    val letter = ('A' + oIdx)
                    canvas.drawText("   $letter. $opt", margin + 12f, y, bodyPaint)
                    y += 14f
                }
                y += 8f
            }

            doc.finishPage(page)
            val dir = File(context.filesDir, "exports").apply { mkdirs() }
            val file = File(dir, "${sanitizePdfFileName("Pangyi_Exam_${System.currentTimeMillis()}")}.pdf")
            file.outputStream().use { doc.writeTo(it) }
            return file
        } finally {
            doc.close()
        }
    }

    /**
     * Transliterates Chinese/Latin Pinyin name into Russian Cyrillic for custom signature cards.
     */
    fun transliterateToRussian(input: String): String {
        val raw = input.trim().lowercase()
        if (raw.isEmpty()) return "Панъи"
        if (RussianTextProcessor.containsCyrillic(raw)) {
            return raw.replaceFirstChar { it.uppercase() }
        }
        val map = listOf(
            "zhang" to "Чжан", "wang" to "Ван", "li" to "Ли", "zhao" to "Чжао",
            "chen" to "Чэнь", "yang" to "Ян", "huang" to "Хуан", "zhou" to "Чжоу",
            "wu" to "У", "xu" to "Сюй", "sun" to "Сунь", "ma" to "Ма",
            "zh" to "чж", "ch" to "ч", "sh" to "ш", "ng" to "н",
            "yu" to "юй", "ya" to "я", "yo" to "ё", "ye" to "е",
            "a" to "а", "b" to "б", "c" to "ц", "d" to "д", "e" to "э",
            "f" to "ф", "g" to "г", "h" to "х", "i" to "и", "j" to "цз",
            "k" to "к", "l" to "л", "m" to "м", "n" to "н", "o" to "о",
            "p" to "п", "q" to "ц", "r" to "ж", "s" to "с", "t" to "т",
            "u" to "у", "v" to "в", "w" to "в", "x" to "с", "y" to "й", "z" to "цз"
        )
        var out = raw
        map.forEach { (k, v) -> out = out.replace(k, v) }
        return out.split(" ").filter { it.isNotBlank() }
            .joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
    }
}
