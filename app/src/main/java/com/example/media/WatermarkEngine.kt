package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

object WatermarkEngine {

    /**
     * Stamps tiled diagonal "DIGI MARKETPLACE" watermarks and a frosted bottom-right badge
     * onto a copy of the source bitmap so preview imagery is protected before purchase/swap.
     */
    fun applyDigiMarketplaceWatermark(
        source: Bitmap,
        storeLabel: String = "Digi Marketplace"
    ): Bitmap {
        val width = source.width.coerceAtLeast(1)
        val height = source.height.coerceAtLeast(1)
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        canvas.drawBitmap(source, 0f, 0f, null)

        val minSide = min(width, height).toFloat()

        // Diagonal tiled translucent watermark
        val diagonalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(82, 255, 255, 255)
            textSize = (minSide * 0.068f).coerceIn(16f, 54f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(4f, 1.5f, 1.5f, Color.argb(120, 0, 0, 0))
        }

        val watermarkText = storeLabel.uppercase()
        canvas.save()
        canvas.rotate(-28f, width / 2f, height / 2f)
        val stepX = max(diagonalPaint.measureText(watermarkText) * 1.45f, width * 0.45f)
        val stepY = max(diagonalPaint.textSize * 3.4f, height * 0.25f)
        var y = -height.toFloat()
        while (y < height * 2f) {
            var x = -width.toFloat()
            while (x < width * 2f) {
                canvas.drawText(watermarkText, x, y, diagonalPaint)
                x += stepX
            }
            y += stepY
        }
        canvas.restore()

        // Crisp frosted badge in bottom-right corner with emerald dot
        val badgeText = "© $storeLabel Preview"
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (minSide * 0.042f).coerceIn(13f, 28f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val textWidth = badgeTextPaint.measureText(badgeText)
        val padH = badgeTextPaint.textSize * 0.75f
        val padV = badgeTextPaint.textSize * 0.45f
        val margin = (minSide * 0.035f).coerceIn(10f, 24f)
        val dotRadius = badgeTextPaint.textSize * 0.26f
        val pillWidth = textWidth + padH * 2f + dotRadius * 3.2f
        val pillHeight = badgeTextPaint.textSize + padV * 2f

        val rect = RectF(
            (width - pillWidth - margin).coerceAtLeast(margin),
            (height - pillHeight - margin).coerceAtLeast(margin),
            (width - margin).coerceAtLeast(margin + 20f),
            (height - margin).coerceAtLeast(margin + 20f)
        )
        val pillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(195, 13, 18, 28)
        }
        val pillStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(210, 34, 197, 94)
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(34, 197, 94)
        }

        val radius = pillHeight / 2f
        canvas.drawRoundRect(rect, radius, radius, pillBgPaint)
        canvas.drawRoundRect(rect, radius, radius, pillStrokePaint)
        canvas.drawCircle(rect.left + padH + dotRadius, rect.centerY(), dotRadius, dotPaint)
        canvas.drawText(
            badgeText,
            rect.left + padH + dotRadius * 3.0f,
            rect.centerY() + badgeTextPaint.textSize * 0.34f,
            badgeTextPaint
        )

        return result
    }

    /**
     * Scales bitmap cleanly and encodes to compact JPEG Base64 (< 220KB) for Firestore syncing.
     */
    fun bitmapToCompactBase64(
        bitmap: Bitmap,
        maxDimension: Int = 512,
        quality: Int = 76
    ): String {
        val ratio = min(
            maxDimension.toFloat() / bitmap.width.coerceAtLeast(1),
            maxDimension.toFloat() / bitmap.height.coerceAtLeast(1)
        ).coerceAtMost(1f)

        val scaled = if (ratio < 1f) {
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * ratio).toInt().coerceAtLeast(1),
                (bitmap.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else {
            bitmap
        }

        var currentQuality = quality
        var bytes: ByteArray
        do {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, currentQuality, out)
            bytes = out.toByteArray()
            currentQuality -= 10
        } while (bytes.size > 165_000 && currentQuality >= 35)

        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun decodeBase64ToBitmap(base64: String?): Bitmap? {
        if (base64.isNullOrBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    fun decodeUriToBitmap(context: Context, uri: Uri, maxDim: Int = 1024): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
            var sampleSize = 1
            while (opts.outWidth / sampleSize > maxDim * 2 || opts.outHeight / sampleSize > maxDim * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Generates a real exportable multi-page PDF document from AI-generated essays or guides.
     */
    fun generatePdfDocument(
        context: Context,
        title: String,
        author: String,
        bodyText: String
    ): File {
        val pdfDocument = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 48f

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(22, 163, 74)
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        val maxLineWidth = pageWidth - margin * 2
        val wrappedLines = mutableListOf<String>()
        bodyText.split("\n").forEach { paragraph ->
            if (paragraph.isBlank()) {
                wrappedLines.add("")
            } else {
                val words = paragraph.split(" ")
                val current = StringBuilder()
                for (word in words) {
                    val candidate = if (current.isEmpty()) word else "$current $word"
                    if (bodyPaint.measureText(candidate) <= maxLineWidth) {
                        current.clear()
                        current.append(candidate)
                    } else {
                        if (current.isNotEmpty()) wrappedLines.add(current.toString())
                        current.clear()
                        current.append(word)
                    }
                }
                if (current.isNotEmpty()) wrappedLines.add(current.toString())
            }
        }

        var lineIdx = 0
        var pageNum = 1
        while (lineIdx < wrappedLines.size || pageNum == 1) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
            val page = pdfDocument.startPage(pageInfo)
            val canvas = page.canvas
            var y = margin + 12f

            if (pageNum == 1) {
                canvas.drawText("DIGI MARKETPLACE • DIGITAL EDITION", margin, y, metaPaint)
                y += 28f
                canvas.drawText(title.take(52), margin, y, titlePaint)
                y += 20f
                canvas.drawText("Author: $author", margin, y, bodyPaint)
                y += 26f
            }

            while (lineIdx < wrappedLines.size && y < pageHeight - margin - 24f) {
                canvas.drawText(wrappedLines[lineIdx], margin, y, bodyPaint)
                y += 17f
                lineIdx++
            }

            canvas.drawText("Page $pageNum — Digi Marketplace", margin, pageHeight - 24f, metaPaint)
            pdfDocument.finishPage(page)
            pageNum++
            if (lineIdx >= wrappedLines.size) break
        }

        val safeName = title.lowercase().replace(Regex("[^a-z0-9]+"), "_").take(36).ifBlank { "document" }
        val file = File(context.cacheDir, "${safeName}_digi.pdf")
        FileOutputStream(file).use { pdfDocument.writeTo(it) }
        pdfDocument.close()
        return file
    }
}
