package com.example.system

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

data class ImportedDocument(
    val displayName: String,
    val mimeType: String,
    val textPreview: String,
    val byteSize: Long
)

object DocumentManager {
    fun loadBitmapUnderLimit(context: Context, uri: Uri, maxDimension: Int = 1440): Bitmap? {
        return runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > maxDimension || bounds.outHeight / sampleSize > maxDimension) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
        }.getOrNull()
    }

    fun readDocumentText(context: Context, uri: Uri): Result<ImportedDocument> = runCatching {
        val resolver = context.contentResolver
        var name = "Document"
        var size = 0L
        resolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
            }
        }
        val mime = resolver.getType(uri) ?: "application/octet-stream"
        val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
        val preview = if (mime.contains("pdf", ignoreCase = true) || name.endsWith(".pdf", true)) {
            extractPrintableAsciiAndUtf8(rawBytes).ifBlank {
                "Binary PDF loaded ($size bytes). Compressed stream PDFs can also be captured in Vision Camera for OCR extraction."
            }
        } else {
            String(rawBytes, Charsets.UTF_8).take(12000)
        }
        ImportedDocument(
            displayName = name,
            mimeType = mime,
            textPreview = preview.take(12000),
            byteSize = if (size > 0) size else rawBytes.size.toLong()
        )
    }

    private fun extractPrintableAsciiAndUtf8(bytes: ByteArray): String {
        val raw = String(bytes, Charsets.ISO_8859_1)
        val matches = Regex("\\(([^()]{3,160})\\)").findAll(raw)
            .map { it.groupValues[1].replace("\\(", "(").replace("\\)", ")") }
            .filter { str -> str.count { it.isLetterOrDigit() || it.isWhitespace() } > str.length * 0.65 }
            .take(120)
            .joinToString(" ")
        return matches.trim()
    }

    fun createPdfFile(context: Context, title: String, body: String): Result<File> = runCatching {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 44f
        val titlePaint = Paint().apply {
            color = Color.rgb(76, 29, 149)
            textSize = 18f
            isFakeBoldText = true
        }
        val bodyPaint = Paint().apply {
            color = Color.BLACK
            textSize = 11.5f
        }

        val lines = wrapLines(body, 78)
        var pageNumber = 1
        var index = 0
        while (index < lines.size || pageNumber == 1) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            val page = doc.startPage(pageInfo)
            val canvas: Canvas = page.canvas
            var y = 56f
            if (pageNumber == 1) {
                canvas.drawText(title.take(64), margin, y, titlePaint)
                y += 28f
            }
            while (index < lines.size && y < pageHeight - 48f) {
                canvas.drawText(lines[index], margin, y, bodyPaint)
                y += 16f
                index++
            }
            doc.finishPage(page)
            pageNumber++
            if (index >= lines.size) break
        }

        val safeName = title.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(32).ifBlank { "SK_AI_Doc" }
        val outFile = File(context.cacheDir, "${safeName}_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }

    fun createTextOrOfficeCompatibleFile(
        context: Context,
        title: String,
        body: String,
        extension: String
    ): Result<File> = runCatching {
        val safeName = title.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(32).ifBlank { "SK_AI_Export" }
        val content = when (extension.lowercase()) {
            "csv" -> if (body.contains(",")) body else "Title,Content\n\"${title.replace("\"", "\"\"")}\",\"${body.replace("\"", "\"\"")}\""
            "rtf" -> "{\\rtf1\\ansi\\deff0 {\\b $title}\\par\\par ${body.replace("\n", "\\par ")}}"
            "html" -> "<!DOCTYPE html><html><head><meta charset=\"utf-8\"><title>$title</title></head><body style=\"font-family:sans-serif;padding:24px\"><h1>$title</h1><pre style=\"white-space:pre-wrap\">$body</pre></body></html>"
            else -> "$title\n\n$body"
        }
        val outFile = File(context.cacheDir, "${safeName}_${System.currentTimeMillis()}.$extension")
        outFile.writeText(content, Charsets.UTF_8)
        outFile
    }

    fun saveBitmapToCache(context: Context, bitmap: Bitmap, prefix: String = "skai_image"): Result<File> = runCatching {
        val outFile = File(context.cacheDir, "${prefix}_${System.currentTimeMillis()}.png")
        FileOutputStream(outFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        outFile
    }

    fun shareFile(context: Context, file: File, mimeType: String): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, "Export ${file.name}")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun wrapLines(text: String, maxChars: Int): List<String> {
        val out = mutableListOf<String>()
        for (paragraph in text.split("\n")) {
            if (paragraph.length <= maxChars) {
                out.add(paragraph)
            } else {
                var remaining = paragraph
                while (remaining.length > maxChars) {
                    val splitAt = remaining.lastIndexOf(' ', maxChars).let { if (it <= 0) maxChars else it }
                    out.add(remaining.substring(0, splitAt))
                    remaining = remaining.substring(splitAt).trimStart()
                }
                if (remaining.isNotEmpty()) out.add(remaining)
            }
        }
        return out
    }
}
