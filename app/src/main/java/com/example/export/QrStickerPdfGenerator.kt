package com.example.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.MediaStore
import com.example.data.model.QrStickerPdfLayoutConfig
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Exact-millimeter PDF QR Sticker Generator & Android PrintManager adapter (Parts 5 & 6).
 *
 * - Converts mm directly to PostScript points (72 pt / 25.4 mm) for true-to-scale physical printing.
 * - Renders ZXing QR modules directly as crisp vector rectangles on the PDF canvas (never blurred).
 * - Supports 25×25, 30×30, 35×35, 40×40 (default), 50×50 mm and Custom W×H mm stickers.
 * - Supports A4, A5, and Custom W×H mm pages with configurable rows, columns, margins & H/V spacing.
 * - Saves PDFs via MediaStore Downloads (zero broad storage permissions) & prints via PrintManager.
 */
object QrStickerPdfGenerator {

    private const val PT_PER_MM = 72f / 25.4f

    fun mmToPoints(mm: Float): Float = mm * PT_PER_MM

    data class GeneratedStickerPdfResult(
        val file: File,
        val pageCount: Int,
        val stickerCount: Int,
        val startQrId: String,
        val endQrId: String
    )

    fun generateStickerPdfFile(
        context: Context,
        qrIds: List<String>,
        layout: QrStickerPdfLayoutConfig = QrStickerPdfLayoutConfig(),
        fileNamePrefix: String = "cagas_qr_stickers",
        isReprint: Boolean = false
    ): GeneratedStickerPdfResult {
        require(qrIds.isNotEmpty()) { "At least one QR ID is required to generate a sticker PDF." }

        val pageWidthPt = mmToPoints(layout.effectivePageWidthMm).roundToInt().coerceAtLeast(170)
        val pageHeightPt = mmToPoints(layout.effectivePageHeightMm).roundToInt().coerceAtLeast(170)
        val stickerW = mmToPoints(layout.stickerWidthMm.coerceAtLeast(15f))
        val stickerH = mmToPoints(layout.stickerHeightMm.coerceAtLeast(15f))
        val marginL = mmToPoints(layout.marginLeftMm.coerceAtLeast(2f))
        val marginT = mmToPoints(layout.marginTopMm.coerceAtLeast(2f))
        val spacingH = mmToPoints(layout.horizontalSpacingMm.coerceAtLeast(0f))
        val spacingV = mmToPoints(layout.verticalSpacingMm.coerceAtLeast(0f))

        val cols = layout.effectiveCols()
        val rows = layout.effectiveRows()
        val perPage = (cols * rows).coerceAtLeast(1)
        val totalPages = ceil(qrIds.size.toDouble() / perPage.toDouble()).toInt().coerceAtLeast(1)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
        }
        val bgPaint = Paint().apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val headerBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(10, 29, 74) // C&A GAS Deep Navy
            style = Paint.Style.FILL
        }
        val headerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val qrModulePaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.FILL
            isAntiAlias = false
        }
        val serialTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val reprintTagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(185, 28, 28)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val qrWriter = QRCodeWriter()
        val qrHints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 0,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )

        val pdf = PdfDocument()
        try {
            for (pageIndex in 0 until totalPages) {
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidthPt, pageHeightPt, pageIndex + 1).create()
                val page = pdf.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawRect(0f, 0f, pageWidthPt.toFloat(), pageHeightPt.toFloat(), bgPaint)

                val startIdx = pageIndex * perPage
                val endIdx = minOf(qrIds.size, startIdx + perPage)

                for (i in startIdx until endIdx) {
                    val slot = i - startIdx
                    val row = slot / cols
                    val col = slot % cols

                    val left = marginL + col * (stickerW + spacingH)
                    val top = marginT + row * (stickerH + spacingV)
                    val right = left + stickerW
                    val bottom = top + stickerH
                    if (right > pageWidthPt + 1f || bottom > pageHeightPt + 1f) continue

                    val qrId = qrIds[i]
                    val stickerRect = RectF(left, top, right, bottom)
                    val cornerRadius = (minOf(stickerW, stickerH) * 0.06f).coerceIn(2f, 6f)

                    // Clip strictly inside sticker bounds so nothing ever overflows
                    canvas.save()
                    canvas.clipRect(stickerRect)
                    canvas.drawRoundRect(stickerRect, cornerRadius, cornerRadius, bgPaint)

                    // Top C&A GAS Header Strip
                    val headerH = (stickerH * 0.16f).coerceIn(8f, 18f)
                    canvas.drawRect(left, top, right, top + headerH, headerBarPaint)
                    headerTextPaint.textSize = (headerH * 0.62f).coerceIn(5.2f, 11f)
                    val headerBaseline = top + headerH * 0.72f
                    val headerLabel = if (isReprint) "C&A GAS • REPRINT" else "C&A GAS"
                    canvas.drawText(headerLabel, left + stickerW / 2f, headerBaseline, headerTextPaint)

                    // Bottom Serial Footer Area
                    val footerH = (stickerH * 0.19f).coerceIn(9f, 20f)
                    val footerTop = bottom - footerH
                    serialTextPaint.textSize = fitTextSize(
                        text = qrId,
                        paint = serialTextPaint,
                        maxWidth = stickerW * 0.90f,
                        preferredSize = (footerH * 0.64f).coerceIn(5.5f, 12.5f)
                    )
                    val serialBaseline = footerTop + footerH * 0.70f
                    canvas.drawText(qrId, left + stickerW / 2f, serialBaseline, serialTextPaint)

                    if (isReprint && stickerH >= mmToPoints(32f)) {
                        reprintTagPaint.textSize = (footerH * 0.30f).coerceIn(4f, 6f)
                        canvas.drawText("SAME PERMANENT ID", left + stickerW / 2f, footerTop + 2f, reprintTagPaint)
                    }

                    // Crisp vector QR Code centered in remaining body with quiet zone
                    val bodyTop = top + headerH
                    val bodyH = (footerTop - bodyTop).coerceAtLeast(10f)
                    val pad = minOf(stickerW, bodyH) * 0.08f
                    val qrSize = (minOf(stickerW - pad * 2f, bodyH - pad * 2f)).coerceAtLeast(8f)
                    val qrLeft = left + (stickerW - qrSize) / 2f
                    val qrTop = bodyTop + (bodyH - qrSize) / 2f

                    val matrix = qrWriter.encode(qrId, BarcodeFormat.QR_CODE, 0, 0, qrHints)
                    val matrixW = matrix.width.coerceAtLeast(1)
                    val matrixH = matrix.height.coerceAtLeast(1)
                    val cellW = qrSize / matrixW.toFloat()
                    val cellH = qrSize / matrixH.toFloat()

                    for (my in 0 until matrixH) {
                        val y0 = qrTop + my * cellH
                        val y1 = y0 + cellH + 0.08f // tiny overlap eliminates hairline gaps in PDF viewers
                        for (mx in 0 until matrixW) {
                            if (matrix[mx, my]) {
                                val x0 = qrLeft + mx * cellW
                                val x1 = x0 + cellW + 0.08f
                                canvas.drawRect(x0, y0, x1, y1, qrModulePaint)
                            }
                        }
                    }

                    // Clean outer cut border
                    canvas.drawRoundRect(
                        RectF(left + 0.4f, top + 0.4f, right - 0.4f, bottom - 0.4f),
                        cornerRadius,
                        cornerRadius,
                        borderPaint
                    )
                    canvas.restore()
                }

                pdf.finishPage(page)
            }

            val dir = File(context.cacheDir, "qr_stickers").apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val safePrefix = fileNamePrefix.lowercase(Locale.US).replace(Regex("[^a-z0-9_]+"), "_")
            val outFile = File(dir, "${safePrefix}_$stamp.pdf")
            FileOutputStream(outFile).use { pdf.writeTo(it) }

            return GeneratedStickerPdfResult(
                file = outFile,
                pageCount = totalPages,
                stickerCount = qrIds.size,
                startQrId = qrIds.first(),
                endQrId = qrIds.last()
            )
        } finally {
            pdf.close()
        }
    }

    /**
     * Renders PDF pages to Bitmaps for in-app live Print Preview (never modifies the PDF file).
     */
    fun renderPdfPreviewBitmaps(file: File, maxPages: Int = 3, maxWidthPx: Int = 900): List<Bitmap> {
        if (!file.exists() || file.length() <= 0L) return emptyList()
        val bitmaps = mutableListOf<Bitmap>()
        runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = minOf(renderer.pageCount, maxPages.coerceAtLeast(1))
                    for (idx in 0 until count) {
                        renderer.openPage(idx).use { page ->
                            val scale = (maxWidthPx.toFloat() / page.width.coerceAtLeast(1)).coerceIn(0.6f, 2.0f)
                            val bmpW = (page.width * scale).roundToInt().coerceAtLeast(120)
                            val bmpH = (page.height * scale).roundToInt().coerceAtLeast(120)
                            val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                            bitmap.eraseColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmaps.add(bitmap)
                        }
                    }
                }
            }
        }
        return bitmaps
    }

    /**
     * Saves the generated PDF into Device Downloads using zero-permission MediaStore (API 29+)
     * or app-specific Downloads folder (API < 29). Fully Google Play Policy compliant.
     */
    fun savePdfToDownloads(context: Context, sourceFile: File, displayName: String = sourceFile.name): Result<String> {
        return runCatching {
            require(sourceFile.exists() && sourceFile.length() > 0L) { "Sticker PDF file does not exist." }
            val safeFileName = if (displayName.endsWith(".pdf", ignoreCase = true)) displayName else "$displayName.pdf"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeFileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/CAGasStickers")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: error("Unable to create Downloads entry.")
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(sourceFile).use { input -> input.copyTo(out) }
                } ?: error("Unable to open Downloads output stream.")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                "Downloads/CAGasStickers/$safeFileName"
            } else {
                val targetDir = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
                    "CAGasStickers"
                ).apply { mkdirs() }
                val dest = File(targetDir, safeFileName)
                sourceFile.copyTo(dest, overwrite = true)
                dest.absolutePath
            }
        }
    }

    /**
     * Launches Android's native PrintManager so Admin can print true-to-scale sticker PDFs directly.
     */
    fun printPdfWithAndroidPrintManager(
        context: Context,
        pdfFile: File,
        jobName: String = "C&A GAS QR Stickers"
    ): Result<Unit> {
        return runCatching {
            require(pdfFile.exists() && pdfFile.length() > 0L) { "PDF file not found for printing." }
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                ?: error("Android Print Service is unavailable on this device.")

            val adapter = object : PrintDocumentAdapter() {
                override fun onLayout(
                    oldAttributes: PrintAttributes?,
                    newAttributes: PrintAttributes,
                    cancellationSignal: CancellationSignal?,
                    callback: LayoutResultCallback,
                    extras: Bundle?
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onLayoutCancelled()
                        return
                    }
                    val info = PrintDocumentInfo.Builder(pdfFile.name)
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                        .build()
                    callback.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out PageRange>?,
                    destination: ParcelFileDescriptor,
                    cancellationSignal: CancellationSignal?,
                    callback: WriteResultCallback
                ) {
                    try {
                        FileInputStream(pdfFile).use { input ->
                            FileOutputStream(destination.fileDescriptor).use { output ->
                                input.copyTo(output)
                            }
                        }
                        if (cancellationSignal?.isCanceled == true) {
                            callback.onWriteCancelled()
                        } else {
                            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                        }
                    } catch (e: Exception) {
                        callback.onWriteFailed(e.localizedMessage ?: "Failed writing print stream")
                    }
                }
            }

            printManager.print(jobName, adapter, PrintAttributes.Builder().build())
        }
    }

    private fun fitTextSize(text: String, paint: Paint, maxWidth: Float, preferredSize: Float): Float {
        var size = preferredSize
        paint.textSize = size
        while (size > 4.5f && paint.measureText(text) > maxWidth) {
            size -= 0.4f
            paint.textSize = size
        }
        return size
    }
}
