package com.rafiq.app.importer

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

/**
 * Text extraction for imported files. Heading detection is a heuristic, so the result is
 * always shown to the student before anything is written, and every heading stays editable
 * afterwards in the library.
 */
object Importer {

    /** Roles keep the book's own order: 1 باب, 2 فصل, 3 مبحث, 4 موضوع, 0 body text. */
    data class Line(var text: String, var role: Int)

    fun roleLabel(role: Int): String = when (role) {
        1 -> "باب"
        2 -> "فصل"
        3 -> "مبحث"
        4 -> "موضوع"
        else -> "نقطة"
    }

    private val babWords = listOf("الباب", "باب", "القسم", "الجزء")
    private val faslWords = listOf("الفصل", "فصل")
    private val mabhathWords = listOf("المبحث", "مبحث")
    private val topicWords = listOf(
        "المطلب", "مطلب", "تعريف", "أركان", "شروط", "أنواع", "الاستثناءات", "استثناء",
        "المسألة", "الفرع", "الخصائص", "الأحكام", "أحكام"
    )
    private val sentenceEnds = listOf(".", "،", "؛", "؟", "!", "…")

    fun fileName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val index = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && c.moveToFirst()) return c.getString(index) ?: "ملف"
        }
        return uri.lastPathSegment ?: "ملف"
    }

    fun readText(context: Context, uri: Uri, name: String): String {
        val lower = name.lowercase()
        return when {
            lower.endsWith(".pdf") -> {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    PDDocument.load(input).use { doc -> PDFTextStripper().getText(doc) }
                } ?: ""
            }
            lower.endsWith(".docx") -> {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                docxText(bytes)
            }
            else -> context.contentResolver.openInputStream(uri)?.use {
                it.readBytes().toString(Charsets.UTF_8)
            } ?: ""
        }
    }

    /** DOCX is a zip; the readable text lives in word/document.xml. */
    fun docxText(bytes: ByteArray): String {
        val builder = StringBuilder()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (entry.name == "word/document.xml") {
                    val xml = zip.readBytes().toString(Charsets.UTF_8)
                    val paragraphs = xml.split("<w:p ", "<w:p>")
                    for (paragraph in paragraphs) {
                        val text = Regex("<w:t[^>]*>(.*?)</w:t>", RegexOption.DOT_MATCHES_ALL)
                            .findAll(paragraph)
                            .joinToString("") { it.groupValues[1] }
                            .replace("&amp;", "&")
                            .replace("&lt;", "<")
                            .replace("&gt;", ">")
                            .trim()
                        if (text.isNotEmpty()) builder.append(text).append('\n')
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return builder.toString()
    }

    fun analyse(text: String): List<Line> {
        val out = ArrayList<Line>()
        for (raw in text.split('\n')) {
            val line = raw.trim().replace(Regex("\\s+"), " ")
            if (line.length < 2) continue
            if (line.length > 400) {
                out.add(Line(line.take(400), 0))
                continue
            }
            out.add(Line(line, guessRole(line)))
        }
        return out
    }

    private fun guessRole(line: String): Int {
        if (line.startsWith("-") || line.startsWith("•") || line.startsWith("*")) return 0
        // A trailing colon or a leading number is the most common heading shape in Arabic books.
        val numbered = Regex("^[0-9٠-٩]+\\s*[-.)]").containsMatchIn(line)
        val endsWithColon = line.endsWith(":")
        val words = line.split(' ').size
        val startsBab = babWords.any { line.startsWith(it) }
        val startsFasl = faslWords.any { line.startsWith(it) }
        val startsMabhath = mabhathWords.any { line.startsWith(it) }
        val startsTopic = topicWords.any { line.startsWith(it) }
        val looksLikeHeading = words <= 7 && line.length <= 60 &&
            sentenceEnds.none { line.endsWith(it) } &&
            line.any { it in '\u0600'..'\u06FF' }
        return when {
            startsBab -> 1
            startsFasl -> 2
            startsMabhath -> 3
            startsTopic -> 4
            endsWithColon && words <= 12 -> 4
            numbered && words <= 10 -> 4
            looksLikeHeading -> 4
            else -> 0
        }
    }

    /** Writes the accepted structure into the database and returns the new subject id. */
    fun create(subjectTitle: String, lines: List<Line>): Long {
        val subjectId = com.rafiq.app.data.Repo.addSubject(subjectTitle)
        var chapterId = -1L
        var topicId = -1L
        for (line in lines) {
            when (line.role) {
                1, 2, 3 -> {
                    chapterId = com.rafiq.app.data.Repo.addChapter(subjectId, line.text)
                    topicId = -1L
                }
                4 -> {
                    if (chapterId < 0) chapterId = com.rafiq.app.data.Repo.addChapter(subjectId, "عام")
                    topicId = com.rafiq.app.data.Repo.addTopic(chapterId, line.text)
                }
                else -> {
                    if (chapterId < 0) chapterId = com.rafiq.app.data.Repo.addChapter(subjectId, "عام")
                    if (topicId < 0) topicId = com.rafiq.app.data.Repo.addTopic(chapterId, "مقدمة")
                    com.rafiq.app.data.Repo.addItem(topicId, "note", line.text)
                }
            }
        }
        return subjectId
    }
}
