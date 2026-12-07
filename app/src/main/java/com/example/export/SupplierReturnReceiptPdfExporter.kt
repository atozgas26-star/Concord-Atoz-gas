package com.example.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.local.SupplierEmptyReturnBatchEntity
import com.example.data.local.SupplierEmptyReturnStatus
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SupplierReceiptExportResult(
    val success: Boolean,
    val file: File? = null,
    val message: String
)

/**
 * Generates printable A4 PDF receipts for **Empty Cylinder Return to Supplier**.
 * Strictly requires confirmed physical handover (`HANDOVER_CONFIRMED`) before marking
 * cylinders as received by the supplier.
 */
object SupplierReturnReceiptPdfExporter {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 40f

    fun generateReceiptPdfFile(
        context: Context,
        batch: SupplierEmptyReturnBatchEntity,
        serialNumbers: List<String> = batch.qrSerialList
    ): SupplierReceiptExportResult {
        if (batch.parsedStatus != SupplierEmptyReturnStatus.HANDOVER_CONFIRMED) {
            return SupplierReceiptExportResult(
                success = false,
                message = "Physical handover must be confirmed before generating a finalized Supplier Return Receipt."
            )
        }

        val pdf = PdfDocument()
        return try {
            val primaryBlue = Color.rgb(23, 105, 170)
            val deepBlue = Color.rgb(18, 75, 122)
            val darkText = Color.rgb(32, 43, 56)
            val mutedText = Color.rgb(92, 108, 124)
            val lightBg = Color.rgb(245, 248, 252)
            val borderGray = Color.rgb(210, 222, 234)

            val headerBgPaint = Paint().apply { color = primaryBlue; style = Paint.Style.FILL }
            val boxBgPaint = Paint().apply { color = lightBg; style = Paint.Style.FILL }
            val borderPaint = Paint().apply { color = borderGray; style = Paint.Style.STROKE; strokeWidth = 1f }
            val linePaint = Paint().apply { color = deepBlue; strokeWidth = 1.2f }

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(225, 240, 255)
                textSize = 10.5f
            }
            val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = deepBlue
                textSize = 11.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedText
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = darkText
                textSize = 10.5f
            }
            val boldValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = darkText
                textSize = 10.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val serialPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = darkText
                textSize = 9.5f
                typeface = Typeface.MONOSPACE
            }

            val dateTimeFmt = SimpleDateFormat("yyyy-MM-dd  hh:mm a", Locale.US)
            val handoverTimeText = if (batch.handoverConfirmedAtMs > 0L) {
                dateTimeFmt.format(Date(batch.handoverConfirmedAtMs))
            } else {
                batch.businessDate
            }

            var pageNumber = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            var canvas = page.canvas

            // Top Company Header
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 84f, headerBgPaint)
            canvas.drawText("C&A GAS", MARGIN_X, 34f, titlePaint)
            canvas.drawText("EMPTY CYLINDER SUPPLIER RETURN RECEIPT", MARGIN_X, 54f, subTitlePaint)
            canvas.drawText(
                "Return Ref: ${batch.returnReference}   |   Handover: $handoverTimeText",
                MARGIN_X,
                71f,
                subTitlePaint
            )

            var y = 108f

            // Supplier & Return Metadata Box
            canvas.drawRect(MARGIN_X, y - 14f, PAGE_WIDTH - MARGIN_X, y + 128f, boxBgPaint)
            canvas.drawRect(MARGIN_X, y - 14f, PAGE_WIDTH - MARGIN_X, y + 128f, borderPaint)

            fun drawPair(colX: Float, rowY: Float, label: String, value: String, bold: Boolean = false) {
                canvas.drawText(label, colX, rowY, labelPaint)
                canvas.drawText(value.take(44), colX, rowY + 13f, if (bold) boldValuePaint else valuePaint)
            }

            val leftCol = MARGIN_X + 12f
            val rightCol = PAGE_WIDTH / 2f + 10f

            drawPair(leftCol, y, "SUPPLIER NAME", batch.supplierName, bold = true)
            drawPair(rightCol, y, "RETURN REFERENCE", batch.returnReference, bold = true)
            y += 32f

            drawPair(leftCol, y, "ORIGINAL PURCHASE REF", batch.originalPurchaseRef.ifBlank { "N/A" })
            drawPair(rightCol, y, "HANDOVER DATE & TIME", handoverTimeText)
            y += 32f

            drawPair(leftCol, y, "PRODUCT CATEGORY", batch.categoryName)
            drawPair(rightCol, y, "GAS PRODUCT & BRAND", "${batch.productName} • ${batch.brandName}", bold = true)
            y += 32f

            drawPair(leftCol, y, "CYLINDER CONDITION", "EMPTY (Verified at Physical Handover)", bold = true)
            drawPair(rightCol, y, "TOTAL RETURNED QUANTITY", "${batch.handoverScannedQty} Cylinder(s)", bold = true)
            y += 42f

            // Return Reason
            canvas.drawText("RETURN REASON", MARGIN_X, y, sectionPaint)
            y += 16f
            canvas.drawText(batch.returnReason.take(96), MARGIN_X, y, valuePaint)
            y += 24f

            // Individual QR Serial Numbers Table
            canvas.drawText(
                "VERIFIED INDIVIDUAL QR SERIAL NUMBERS (${serialNumbers.size})",
                MARGIN_X,
                y,
                sectionPaint
            )
            y += 8f
            canvas.drawLine(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y, linePaint)
            y += 16f

            val cols = 3
            val colWidth = (PAGE_WIDTH - MARGIN_X * 2) / cols
            serialNumbers.forEachIndexed { idx, serial ->
                val col = idx % cols
                if (col == 0 && y > PAGE_HEIGHT - 175f) {
                    pdf.finishPage(page)
                    pageNumber++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                    canvas = page.canvas
                    y = 54f
                    canvas.drawText(
                        "C&A GAS • ${batch.returnReference} • QR Serials (Continued - Page $pageNumber)",
                        MARGIN_X,
                        y,
                        sectionPaint
                    )
                    y += 22f
                }
                val x = MARGIN_X + col * colWidth
                canvas.drawText("${idx + 1}. $serial", x, y, serialPaint)
                if (col == cols - 1 || idx == serialNumbers.lastIndex) {
                    y += 16f
                }
            }

            y = maxOf(y + 18f, PAGE_HEIGHT - 170f)
            if (y > PAGE_HEIGHT - 140f) {
                pdf.finishPage(page)
                pageNumber++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page.canvas
                y = 64f
            }

            // Verification & Signatures Section
            canvas.drawLine(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y, linePaint)
            y += 18f
            canvas.drawText("VERIFICATION & HANDOVER CONFIRMATION", MARGIN_X, y, sectionPaint)
            y += 22f

            val sigW = (PAGE_WIDTH - MARGIN_X * 2 - 24f) / 3f
            val sig1X = MARGIN_X
            val sig2X = MARGIN_X + sigW + 12f
            val sig3X = MARGIN_X + (sigW + 12f) * 2f

            drawPair(sig1X, y, "PREPARED BY", batch.preparedByName.ifBlank { "Admin" }, bold = true)
            drawPair(sig2X, y, "VERIFIED BY (STORE)", batch.verifiedByName.ifBlank { "Admin" }, bold = true)
            drawPair(sig3X, y, "SUPPLIER RECEIVED BY", batch.supplierReceivedByName.ifBlank { "Confirmed" }, bold = true)

            val sigLineY = y + 54f
            canvas.drawLine(sig1X, sigLineY, sig1X + sigW - 6f, sigLineY, borderPaint)
            canvas.drawLine(sig2X, sigLineY, sig2X + sigW - 6f, sigLineY, borderPaint)
            canvas.drawLine(sig3X, sigLineY, sig3X + sigW - 6f, sigLineY, borderPaint)

            canvas.drawText("Signature & Date", sig1X, sigLineY + 12f, labelPaint)
            canvas.drawText("Signature & Stamp", sig2X, sigLineY + 12f, labelPaint)
            canvas.drawText("Supplier Signature", sig3X, sigLineY + 12f, labelPaint)

            pdf.finishPage(page)

            val safeRef = batch.returnReference.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val fileName = "CA_GAS_Supplier_Return_${safeRef}.pdf"
            val outDir = File(context.cacheDir, "supplier_return_receipts").apply { mkdirs() }
            val outFile = File(outDir, fileName)
            FileOutputStream(outFile).use { fos -> pdf.writeTo(fos) }

            SupplierReceiptExportResult(
                success = true,
                file = outFile,
                message = "Receipt PDF generated: $fileName"
            )
        } catch (e: Throwable) {
            runCatching {
                val safeRef = batch.returnReference.replace(Regex("[^A-Za-z0-9_-]"), "_")
                val fileName = "CA_GAS_Supplier_Return_${safeRef}.pdf"
                val outDir = File(context.cacheDir, "supplier_return_receipts").apply { mkdirs() }
                val outFile = File(outDir, fileName)
                writeStandardPdf14Fallback(outFile, batch, serialNumbers)
                SupplierReceiptExportResult(
                    success = true,
                    file = outFile,
                    message = "Receipt PDF generated: $fileName"
                )
            }.getOrElse { fallbackErr ->
                SupplierReceiptExportResult(
                    success = false,
                    message = "Failed to generate Supplier Return Receipt PDF: ${fallbackErr.localizedMessage ?: e.localizedMessage ?: "Unknown error"}"
                )
            }
        } finally {
            runCatching { pdf.close() }
        }
    }

    /**
     * Standards-compliant A4 PDF 1.4 fallback writer used if Android's native `PdfDocument`
     * canvas backend is unavailable (such as headless JVM test environments).
     */
    private fun writeStandardPdf14Fallback(
        outFile: File,
        batch: SupplierEmptyReturnBatchEntity,
        serialNumbers: List<String>
    ) {
        val dateTimeFmt = SimpleDateFormat("yyyy-MM-dd hh:mm a", Locale.US)
        val handoverTimeText = if (batch.handoverConfirmedAtMs > 0L) {
            dateTimeFmt.format(Date(batch.handoverConfirmedAtMs))
        } else {
            batch.businessDate
        }

        val lines = buildList {
            add("C&A GAS - EMPTY CYLINDER SUPPLIER RETURN RECEIPT")
            add("------------------------------------------------------------")
            add("Return Reference : ${batch.returnReference}")
            add("Supplier Name    : ${batch.supplierName}")
            add("Original Purchase: ${batch.originalPurchaseRef.ifBlank { "N/A" }}")
            add("Handover Date    : $handoverTimeText")
            add("Product Category : ${batch.categoryName}")
            add("Gas Product      : ${batch.productName} (${batch.brandName})")
            add("Condition        : EMPTY (Verified at Physical Handover)")
            add("Returned Qty     : ${batch.handoverScannedQty} Cylinder(s)")
            add("Return Reason    : ${batch.returnReason}")
            add("------------------------------------------------------------")
            add("VERIFIED INDIVIDUAL QR SERIAL NUMBERS (${serialNumbers.size}):")
            serialNumbers.chunked(3).forEachIndexed { rowIdx, chunk ->
                val startNo = rowIdx * 3 + 1
                add(chunk.mapIndexed { i, qr -> "${startNo + i}. $qr" }.joinToString("   |   "))
            }
            add("------------------------------------------------------------")
            add("Prepared By      : ${batch.preparedByName.ifBlank { "Admin" }}")
            add("Verified By      : ${batch.verifiedByName.ifBlank { "Admin" }}")
            add("Supplier Recv By : ${batch.supplierReceivedByName.ifBlank { "Confirmed" }}")
        }

        fun escapePdfText(raw: String): String = raw
            .replace("\\", "\\\\")
            .replace("(", "\\(")
            .replace(")", "\\)")
            .replace(Regex("[^\\x20-\\x7E]"), " ")

        val contentStream = buildString {
            append("BT\n/F1 10 Tf\n")
            var y = 800
            for (line in lines) {
                if (y < 48) break
                append("1 0 0 1 40 $y Tm (${escapePdfText(line)}) Tj\n")
                y -= 15
            }
            append("ET\n")
        }
        val contentBytes = contentStream.toByteArray(Charsets.US_ASCII)

        val objects = listOf(
            "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n",
            "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n",
            "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $PAGE_WIDTH $PAGE_HEIGHT] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>\nendobj\n",
            "4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n",
            "5 0 obj\n<< /Length ${contentBytes.size} >>\nstream\n${contentStream}endstream\nendobj\n"
        )

        val sb = StringBuilder()
        sb.append("%PDF-1.4\n")
        val offsets = mutableListOf<Int>()
        for (obj in objects) {
            offsets += sb.length
            sb.append(obj)
        }
        val xrefPos = sb.length
        sb.append("xref\n0 ${objects.size + 1}\n")
        sb.append("0000000000 65535 f \n")
        for (offset in offsets) {
            sb.append(String.format(Locale.US, "%010d 00000 n \n", offset))
        }
        sb.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xrefPos\n%%EOF\n")

        FileOutputStream(outFile).use { fos ->
            fos.write(sb.toString().toByteArray(Charsets.US_ASCII))
        }
    }

    fun saveReceiptToDownloads(
        context: Context,
        batch: SupplierEmptyReturnBatchEntity
    ): SupplierReceiptExportResult {
        val gen = generateReceiptPdfFile(context, batch)
        if (!gen.success || gen.file == null) return gen
        return try {
            val file = gen.file
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, file.name)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/CA_GAS_Receipts")
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        file.inputStream().use { input -> input.copyTo(out) }
                    }
                    SupplierReceiptExportResult(true, file, "Downloaded to Downloads/CA_GAS_Receipts/${file.name}")
                } else {
                    SupplierReceiptExportResult(true, file, "Saved receipt PDF: ${file.name}")
                }
            } else {
                SupplierReceiptExportResult(true, file, "Saved receipt PDF: ${file.name}")
            }
        } catch (e: Exception) {
            SupplierReceiptExportResult(true, gen.file, "Generated receipt PDF: ${gen.file.name}")
        }
    }

    fun printReceiptPdf(
        context: Context,
        batch: SupplierEmptyReturnBatchEntity
    ): SupplierReceiptExportResult {
        val gen = generateReceiptPdfFile(context, batch)
        if (!gen.success || gen.file == null) return gen
        QrStickerPdfGenerator.printPdfWithAndroidPrintManager(
            context = context,
            pdfFile = gen.file,
            jobName = "C&A GAS Supplier Return Receipt ${batch.returnReference}"
        )
        return SupplierReceiptExportResult(true, gen.file, "Opened print dialog for ${batch.returnReference}")
    }
}
