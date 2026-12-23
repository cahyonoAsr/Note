package com.example.data.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.model.ExportFormat
import com.example.data.model.FolderItem
import com.example.data.model.NoteItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ExportResult(
    val fileName: String,
    val format: ExportFormat,
    val shareUri: Uri,
    val savedLocationHint: String
)

/**
 * Real multi-format exporter producing standards-compliant TXT, PDF, CSV, and DOCX files.
 * Saves copies to external `Documents/NotaVault/Exports/` AND returns a FileProvider Uri for instant sharing.
 */
class NoteExportManager(private val context: Context) {

    private fun formatDisplayDate(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.forLanguageTag("id-ID")).format(Date(millis))

    private fun formatFileStamp(): String =
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

    suspend fun exportNotes(
        notes: List<NoteItem>,
        folders: Map<String, FolderItem>,
        format: ExportFormat,
        baseName: String = "CatatanAI_Export"
    ): Result<ExportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val safeBase = baseName
                .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                .take(40)
                .ifBlank { "CatatanAI" }
            val fileName = "${safeBase}_${formatFileStamp()}.${format.extension}"

            val bytes: ByteArray = when (format) {
                ExportFormat.TXT -> buildTxtBytes(notes, folders)
                ExportFormat.CSV -> buildCsvBytes(notes, folders)
                ExportFormat.PDF -> buildPdfBytes(notes, folders)
                ExportFormat.DOCX -> buildDocxBytes(notes, folders)
            }

            // 1. Write to shareable cache directory for FileProvider
            val exportCacheDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val shareFile = File(exportCacheDir, fileName)
            shareFile.writeBytes(bytes)
            val shareUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                shareFile
            )

            // 2. Also persist copy into external Documents/NotaVault/Exports/
            val locationHint = saveCopyToExternalDocuments(fileName, format.mimeType, bytes)

            ExportResult(
                fileName = fileName,
                format = format,
                shareUri = shareUri,
                savedLocationHint = locationHint
            )
        }
    }

    private fun saveCopyToExternalDocuments(
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): String {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "Documents/NotaVault/Exports/")
                }
                val uri = resolver.insert(MediaStore.Files.getContentUri("external"), values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { it.write(bytes) }
                }
                "Documents/NotaVault/Exports/$fileName"
            } else {
                val dir = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS),
                    "NotaVault/Exports"
                ).apply { mkdirs() }
                val outFile = File(dir, fileName)
                outFile.writeBytes(bytes)
                outFile.absolutePath
            }
        } catch (_: Exception) {
            "Cache Ekspor/$fileName"
        }
    }

    private fun buildTxtBytes(notes: List<NoteItem>, folders: Map<String, FolderItem>): ByteArray {
        val text = buildString {
            notes.forEachIndexed { idx, note ->
                if (idx > 0) appendLine("\n==================================================\n")
                appendLine("JUDUL: ${note.title.ifBlank { "(Tanpa Judul)" }}")
                appendLine("JENIS: ${note.noteType.label}")
                val folderName = folders[note.folderId]?.name.orEmpty()
                if (folderName.isNotBlank()) appendLine("FOLDER: $folderName")
                appendLine("DIPERBARUI: ${formatDisplayDate(note.updatedAtMillis)}")
                appendLine("--------------------------------------------------")
                if (note.content.isNotBlank()) {
                    appendLine(note.content)
                    appendLine()
                }
                if (note.checklist.isNotEmpty()) {
                    appendLine("DAFTAR:")
                    note.checklist.forEach { item ->
                        appendLine("${if (item.checked) "[x]" else "[ ]"} ${item.text}")
                    }
                    appendLine()
                }
                if (note.aiSummary.isNotBlank()) {
                    appendLine("RINGKASAN AI:")
                    appendLine(note.aiSummary)
                    appendLine()
                }
                if (note.audioTranscript.isNotBlank()) {
                    appendLine("TRANSKRIP AUDIO AI:")
                    appendLine(note.audioTranscript)
                    appendLine()
                }
                if (note.audioKeyPoints.isNotBlank()) {
                    appendLine("POIN PENTING AUDIO:")
                    appendLine(note.audioKeyPoints)
                    appendLine()
                }
                if (note.audioTranslation.isNotBlank()) {
                    appendLine("TERJEMAHAN (${note.audioTranslationLang}):")
                    appendLine(note.audioTranslation)
                    appendLine()
                }
                if (note.ocrText.isNotBlank()) {
                    appendLine("TEKS SCAN / OCR:")
                    appendLine(note.ocrText)
                    appendLine()
                }
            }
        }
        return text.toByteArray(StandardCharsets.UTF_8)
    }

    private fun buildCsvBytes(notes: List<NoteItem>, folders: Map<String, FolderItem>): ByteArray {
        val sb = StringBuilder()
        // UTF-8 BOM for Microsoft Excel / Google Sheets compatibility
        sb.append('\uFEFF')
        sb.appendLine(
            "ID,Judul,Jenis,Folder,Disematkan,Diarsipkan,Isi Catatan,Daftar Periksa,Ringkasan AI,Transkrip Audio,Poin Penting Audio,Terjemahan Audio,Teks Scan OCR,Jumlah Karakter,Diperbarui"
        )
        notes.forEach { note ->
            val folderName = folders[note.folderId]?.name.orEmpty()
            val checklistFlat = note.checklist.joinToString(" | ") {
                "${if (it.checked) "[x]" else "[ ]"} ${it.text}"
            }
            val row = listOf(
                note.id,
                note.title,
                note.noteType.label,
                folderName,
                if (note.pinned) "Ya" else "Tidak",
                if (note.archived) "Ya" else "Tidak",
                note.content,
                checklistFlat,
                note.aiSummary,
                note.audioTranscript,
                note.audioKeyPoints,
                note.audioTranslation,
                note.ocrText,
                note.totalCharCount.toString(),
                formatDisplayDate(note.updatedAtMillis)
            ).joinToString(",") { csvEscape(it) }
            sb.appendLine(row)
        }
        return sb.toString().toByteArray(StandardCharsets.UTF_8)
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    private fun buildPdfBytes(notes: List<NoteItem>, folders: Map<String, FolderItem>): ByteArray {
        val pdfDocument = PdfDocument()
        val pageWidth = 595 // A4 points
        val pageHeight = 842
        val margin = 44f
        val contentWidth = (pageWidth - margin * 2).toInt()

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(198, 62, 42)
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(110, 95, 92)
            textSize = 10f
        }
        val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(35, 25, 24)
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(35, 25, 24)
            textSize = 11f
        }
        val dividerPaint = Paint().apply {
            color = Color.rgb(216, 194, 190)
            strokeWidth = 1f
        }

        var pageNumber = 1
        var page = pdfDocument.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var y = margin

        fun newPage() {
            pdfDocument.finishPage(page)
            pageNumber++
            page = pdfDocument.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            canvas = page.canvas
            y = margin
        }

        fun drawWrappedText(text: String, paint: TextPaint, spacingAfter: Float = 8f) {
            if (text.isBlank()) return
            // Split very long text into chunks by paragraphs so StaticLayout stays fast & paginated
            val paragraphs = text.split("\n")
            paragraphs.forEach { para ->
                val layout = StaticLayout.Builder.obtain(para, 0, para.length, paint, contentWidth)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(2f, 1.15f)
                    .build()
                for (lineIdx in 0 until layout.lineCount) {
                    val lineHeight = (layout.getLineBottom(lineIdx) - layout.getLineTop(lineIdx)).toFloat()
                    if (y + lineHeight > pageHeight - margin) {
                        newPage()
                    }
                    val start = layout.getLineStart(lineIdx)
                    val end = layout.getLineEnd(lineIdx)
                    val lineText = para.substring(start, end)
                    canvas.drawText(lineText, margin, y - paint.fontMetrics.ascent, paint)
                    y += lineHeight
                }
                y += 3f
            }
            y += spacingAfter
        }

        fun drawBitmapIfExists(path: String) {
            if (path.isBlank()) return
            val file = File(path)
            if (!file.exists()) return
            val rawBmp = BitmapFactory.decodeFile(file.absolutePath) ?: return
            val maxW = contentWidth.toFloat()
            val maxH = 220f
            val scale = minOf(maxW / rawBmp.width, maxH / rawBmp.height, 1f)
            val targetW = (rawBmp.width * scale).toInt().coerceAtLeast(1)
            val targetH = (rawBmp.height * scale).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(rawBmp, targetW, targetH, true)
            if (y + targetH > pageHeight - margin) newPage()
            canvas.drawBitmap(scaled, margin, y, null)
            y += targetH + 12f
            if (scaled != rawBmp) scaled.recycle()
            rawBmp.recycle()
        }

        notes.forEachIndexed { index, note ->
            if (index > 0) {
                if (y + 80f > pageHeight - margin) newPage()
                canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
                y += 16f
            }

            drawWrappedText(note.title.ifBlank { "(Tanpa Judul)" }, titlePaint, 4f)
            val folderName = folders[note.folderId]?.name.orEmpty()
            val meta = buildString {
                append("CatatanAI • ${note.noteType.label}")
                if (folderName.isNotBlank()) append(" • Folder: $folderName")
                append(" • ${formatDisplayDate(note.updatedAtMillis)}")
            }
            drawWrappedText(meta, metaPaint, 10f)

            if (note.content.isNotBlank()) {
                drawWrappedText(note.content, bodyPaint, 8f)
            }
            if (note.checklist.isNotEmpty()) {
                drawWrappedText("Daftar Periksa", sectionPaint, 4f)
                val listText = note.checklist.joinToString("\n") {
                    "${if (it.checked) "☑" else "☐"} ${it.text}"
                }
                drawWrappedText(listText, bodyPaint, 8f)
            }
            if (note.aiSummary.isNotBlank()) {
                drawWrappedText("Ringkasan AI", sectionPaint, 4f)
                drawWrappedText(note.aiSummary, bodyPaint, 8f)
            }
            if (note.audioTranscript.isNotBlank()) {
                drawWrappedText("Transkrip Audio AI", sectionPaint, 4f)
                drawWrappedText(note.audioTranscript, bodyPaint, 8f)
            }
            if (note.audioKeyPoints.isNotBlank()) {
                drawWrappedText("Poin Penting Audio", sectionPaint, 4f)
                drawWrappedText(note.audioKeyPoints, bodyPaint, 8f)
            }
            if (note.audioTranslation.isNotBlank()) {
                drawWrappedText("Terjemahan (${note.audioTranslationLang})", sectionPaint, 4f)
                drawWrappedText(note.audioTranslation, bodyPaint, 8f)
            }
            if (note.ocrText.isNotBlank()) {
                drawWrappedText("Teks Hasil Scan / OCR", sectionPaint, 4f)
                drawWrappedText(note.ocrText, bodyPaint, 8f)
            }
            drawBitmapIfExists(note.imageLocalPath)
            drawBitmapIfExists(note.canvasLocalPath)
        }

        pdfDocument.finishPage(page)
        val out = ByteArrayOutputStream()
        pdfDocument.writeTo(out)
        pdfDocument.close()
        return out.toByteArray()
    }

    /**
     * Generates a valid Office Open XML `.docx` archive openable directly in Google Docs / MS Word.
     */
    private fun buildDocxBytes(notes: List<NoteItem>, folders: Map<String, FolderItem>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            zip.write(
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>""".toByteArray(StandardCharsets.UTF_8)
            )
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("_rels/.rels"))
            zip.write(
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>""".toByteArray(StandardCharsets.UTF_8)
            )
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("word/_rels/document.xml.rels"))
            zip.write(
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"/>""".toByteArray(
                    StandardCharsets.UTF_8
                )
            )
            zip.closeEntry()

            val bodyXml = buildString {
                notes.forEachIndexed { idx, note ->
                    if (idx > 0) {
                        append(docxParagraph("────────────────────────────────────────", bold = false))
                    }
                    append(docxParagraph(note.title.ifBlank { "(Tanpa Judul)" }, bold = true, sizeHalfPts = 32))
                    val folderName = folders[note.folderId]?.name.orEmpty()
                    val meta = buildString {
                        append("Jenis: ${note.noteType.label}")
                        if (folderName.isNotBlank()) append(" | Folder: $folderName")
                        append(" | Diperbarui: ${formatDisplayDate(note.updatedAtMillis)}")
                    }
                    append(docxParagraph(meta, bold = false, sizeHalfPts = 18))

                    note.content.split("\n").forEach { line ->
                        append(docxParagraph(line, bold = false))
                    }
                    if (note.checklist.isNotEmpty()) {
                        append(docxParagraph("Daftar Periksa:", bold = true))
                        note.checklist.forEach { item ->
                            val prefix = if (item.checked) "[x] " else "[ ] "
                            append(docxParagraph(prefix + item.text, bold = false))
                        }
                    }
                    if (note.aiSummary.isNotBlank()) {
                        append(docxParagraph("Ringkasan AI:", bold = true))
                        note.aiSummary.split("\n").forEach { append(docxParagraph(it, bold = false)) }
                    }
                    if (note.audioTranscript.isNotBlank()) {
                        append(docxParagraph("Transkrip Audio AI:", bold = true))
                        note.audioTranscript.split("\n").forEach { append(docxParagraph(it, bold = false)) }
                    }
                    if (note.audioKeyPoints.isNotBlank()) {
                        append(docxParagraph("Poin Penting Audio:", bold = true))
                        note.audioKeyPoints.split("\n").forEach { append(docxParagraph(it, bold = false)) }
                    }
                    if (note.audioTranslation.isNotBlank()) {
                        append(docxParagraph("Terjemahan (${note.audioTranslationLang}):", bold = true))
                        note.audioTranslation.split("\n").forEach { append(docxParagraph(it, bold = false)) }
                    }
                    if (note.ocrText.isNotBlank()) {
                        append(docxParagraph("Teks Scan / OCR:", bold = true))
                        note.ocrText.split("\n").forEach { append(docxParagraph(it, bold = false)) }
                    }
                }
            }

            zip.putNextEntry(ZipEntry("word/document.xml"))
            zip.write(
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    $bodyXml
    <w:sectPr><w:pgSz w:w="11906" w:h="16838"/></w:sectPr>
  </w:body>
</w:document>""".toByteArray(StandardCharsets.UTF_8)
            )
            zip.closeEntry()
        }
        return out.toByteArray()
    }

    private fun docxParagraph(text: String, bold: Boolean, sizeHalfPts: Int = 22): String {
        val escaped = text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
        val boldXml = if (bold) "<w:b/>" else ""
        return """<w:p><w:r><w:rPr>$boldXml<w:sz w:val="$sizeHalfPts"/></w:rPr><w:t xml:space="preserve">$escaped</w:t></w:r></w:p>"""
    }
}
