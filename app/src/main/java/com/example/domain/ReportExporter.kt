package com.example.domain

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ReportExporter {

    suspend fun writePdfReport(
        context: Context,
        uri: Uri,
        title: String,
        subtitle: String,
        lines: List<String>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val document = PdfDocument()
            val pageWidth = 595
            val pageHeight = 842
            val titlePaint = Paint().apply {
                color = Color.rgb(11, 31, 58)
                textSize = 18f
                isFakeBoldText = true
            }
            val subtitlePaint = Paint().apply {
                color = Color.rgb(29, 111, 242)
                textSize = 11f
                isFakeBoldText = true
            }
            val bodyPaint = Paint().apply {
                color = Color.rgb(30, 41, 59)
                textSize = 10f
            }
            val rulePaint = Paint().apply {
                color = Color.rgb(208, 220, 235)
                strokeWidth = 1f
            }

            var pageNum = 1
            var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            var canvas = page.canvas
            var y = 52f

            canvas.drawText(title, 40f, y, titlePaint)
            y += 18f
            canvas.drawText(subtitle, 40f, y, subtitlePaint)
            y += 12f
            canvas.drawLine(40f, y, pageWidth - 40f, y, rulePaint)
            y += 22f

            for (rawLine in lines) {
                val wrapped = wrapLine(rawLine, 84)
                for (segment in wrapped) {
                    if (y > pageHeight - 50) {
                        document.finishPage(page)
                        pageNum++
                        page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                        canvas = page.canvas
                        y = 48f
                    }
                    canvas.drawText(segment, 40f, y, bodyPaint)
                    y += 15f
                }
            }

            document.finishPage(page)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                document.writeTo(out)
            } ?: error("Unable to open output stream for PDF export.")
            document.close()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun writeCsvReport(
        context: Context,
        uri: Uri,
        headers: List<String>,
        rows: List<List<String>>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val sb = StringBuilder()
            sb.appendLine(headers.joinToString(",") { escapeCsv(it) })
            for (row in rows) {
                sb.appendLine(row.joinToString(",") { escapeCsv(it) })
            }
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(sb.toString().toByteArray(Charsets.UTF_8))
            } ?: error("Unable to open output stream for CSV export.")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun escapeCsv(value: String): String {
        val clean = value.replace("\"", "\"\"")
        return "\"$clean\""
    }

    private fun wrapLine(text: String, maxChars: Int): List<String> {
        if (text.length <= maxChars) return listOf(text)
        val out = mutableListOf<String>()
        var idx = 0
        while (idx < text.length) {
            val end = minOf(idx + maxChars, text.length)
            out += text.substring(idx, end)
            idx = end
        }
        return out
    }
}
