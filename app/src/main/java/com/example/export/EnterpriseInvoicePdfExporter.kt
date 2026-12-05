package com.example.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.local.EnterpriseInvoiceEntity
import com.example.data.local.EnterpriseInvoiceItemEntity
import com.example.data.local.VatConfigEntity
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.Locale

/**
 * Branded C&A GAS UAE VAT-Compliant Tax Invoice PDF generator.
 * Prints C&A GAS header (Umm Al Quwain, UAE), configurable TRN, Invoice #,
 * customer details, itemized cylinder table, discount, delivery charge,
 * 5% UAE VAT breakdown, Grand Total in AED, and payment/credit status.
 */
object EnterpriseInvoicePdfExporter {

    fun createInvoicePdfFile(context: Context, invoiceNumber: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = invoiceNumber.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_")
        return File(dir, "ca_gas_tax_invoice_${safeName}.pdf")
    }

    fun exportInvoiceToFile(
        context: Context,
        invoice: EnterpriseInvoiceEntity,
        items: List<EnterpriseInvoiceItemEntity>,
        vatConfig: VatConfigEntity
    ): File {
        val file = createInvoicePdfFile(context, invoice.invoiceNumber)
        FileOutputStream(file).use { out ->
            writeTaxInvoicePdf(invoice, items, vatConfig, out)
        }
        return file
    }

    fun buildPlainTextReceipt(
        invoice: EnterpriseInvoiceEntity,
        items: List<EnterpriseInvoiceItemEntity>,
        vatConfig: VatConfigEntity
    ): String = buildString {
        val title = if (invoice.invoiceType == "CREDIT_NOTE") "TAX CREDIT NOTE" else "UAE TAX INVOICE"
        appendLine("====================================")
        appendLine(vatConfig.companyName)
        appendLine(vatConfig.companyAddress)
        appendLine("TRN: ${vatConfig.companyTrn.ifBlank { "Not Configured" }}")
        appendLine("Tel: ${vatConfig.companyPhone}")
        appendLine("====================================")
        appendLine("$title #${invoice.invoiceNumber}")
        appendLine("Date: ${invoice.invoiceDate}   Due: ${invoice.dueDate}")
        appendLine("Customer: ${invoice.customerName}")
        if (invoice.customerMobile.isNotBlank()) appendLine("Mobile: ${invoice.customerMobile}")
        if (invoice.customerAddress.isNotBlank()) appendLine("Address: ${invoice.customerAddress}")
        if (invoice.customerTrn.isNotBlank()) appendLine("Customer TRN: ${invoice.customerTrn}")
        appendLine("------------------------------------")
        items.forEach { item ->
            appendLine(
                String.format(
                    Locale.US,
                    "%s x%d @ %.2f = %.2f AED",
                    item.productName,
                    item.quantity,
                    item.unitPriceAed,
                    item.lineTotalAed
                )
            )
        }
        appendLine("------------------------------------")
        appendLine(String.format(Locale.US, "Subtotal: %.2f AED", invoice.subtotalAed))
        if (invoice.discountAed > 0.0) {
            appendLine(String.format(Locale.US, "Discount: -%.2f AED", invoice.discountAed))
        }
        if (invoice.deliveryChargeAed > 0.0) {
            appendLine(String.format(Locale.US, "Delivery Charge: %.2f AED", invoice.deliveryChargeAed))
        }
        appendLine(
            String.format(
                Locale.US,
                "Taxable Amount: %.2f AED | VAT (%.1f%%): %.2f AED",
                invoice.taxableAmountAed,
                invoice.vatRatePercent,
                invoice.vatAmountAed
            )
        )
        appendLine(String.format(Locale.US, "GRAND TOTAL: %.2f AED", invoice.grandTotalAed))
        appendLine(
            String.format(
                Locale.US,
                "Paid: %.2f AED | Balance Due: %.2f AED (%s)",
                invoice.paidAmountAed,
                invoice.balanceDueAed,
                invoice.paymentStatus
            )
        )
        appendLine("====================================")
        appendLine("Thank you for choosing C&A GAS.")
    }

    fun writeTaxInvoicePdf(
        invoice: EnterpriseInvoiceEntity,
        items: List<EnterpriseInvoiceItemEntity>,
        vatConfig: VatConfigEntity,
        outputStream: OutputStream
    ) {
        val pageWidth = 595 // A4 Portrait
        val pageHeight = 842
        val margin = 36f

        val pdf = PdfDocument()
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
        val canvas = page.canvas

        val navyPaint = Paint().apply { color = Color.rgb(10, 29, 74) }
        val orangePaint = Paint().apply { color = Color.rgb(234, 88, 12) }
        val softBgPaint = Paint().apply { color = Color.rgb(241, 245, 249) }
        val linePaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 1f
        }
        val headerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            textSize = 9.5f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 9.8f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 8.8f
        }
        val totalHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(10, 29, 74)
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        // Brand Banner
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 78f, navyPaint)
        canvas.drawRect(0f, 78f, pageWidth.toFloat(), 83f, orangePaint)
        canvas.drawText(vatConfig.companyName, margin, 32f, headerTextPaint)
        canvas.drawText("${vatConfig.companyAddress}  •  Tel: ${vatConfig.companyPhone}", margin, 50f, headerSubPaint)
        canvas.drawText("UAE TRN: ${vatConfig.companyTrn.ifBlank { "Not Configured" }}", margin, 65f, headerSubPaint)

        val docTitle = if (invoice.invoiceType == "CREDIT_NOTE") "TAX CREDIT NOTE" else "TAX INVOICE"
        val titleW = headerTextPaint.measureText(docTitle)
        canvas.drawText(docTitle, pageWidth - margin - titleW, 34f, headerTextPaint)
        val numText = "#${invoice.invoiceNumber}"
        canvas.drawText(numText, pageWidth - margin - headerSubPaint.measureText(numText), 52f, headerSubPaint)

        // Bill-To & Invoice Meta Block
        var y = 106f
        canvas.drawRect(margin, y - 14f, pageWidth - margin, y + 66f, softBgPaint)
        canvas.drawText("BILL TO:", margin + 10f, y + 2f, boldPaint)
        canvas.drawText(invoice.customerName, margin + 10f, y + 18f, bodyPaint)
        if (invoice.customerMobile.isNotBlank()) {
            canvas.drawText("Mobile: ${invoice.customerMobile}", margin + 10f, y + 32f, mutedPaint)
        }
        if (invoice.customerAddress.isNotBlank()) {
            canvas.drawText(invoice.customerAddress.take(56), margin + 10f, y + 46f, mutedPaint)
        }
        if (invoice.customerTrn.isNotBlank()) {
            canvas.drawText("Customer TRN: ${invoice.customerTrn}", margin + 10f, y + 60f, mutedPaint)
        }

        val rightCol = pageWidth / 2f + 30f
        canvas.drawText("Invoice Date: ${invoice.invoiceDate}", rightCol, y + 4f, bodyPaint)
        canvas.drawText("Due Date: ${invoice.dueDate}", rightCol, y + 20f, bodyPaint)
        canvas.drawText("Type: ${invoice.invoiceType} (${invoice.taxMode})", rightCol, y + 36f, bodyPaint)
        canvas.drawText("Status: ${invoice.paymentStatus}", rightCol, y + 52f, boldPaint)

        // Line Items Table Header
        y = 196f
        canvas.drawRect(margin, y, pageWidth - margin, y + 24f, navyPaint)
        val thPaint = Paint(headerSubPaint).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("PRODUCT / DESCRIPTION", margin + 8f, y + 16f, thPaint)
        canvas.drawText("QTY", 330f, y + 16f, thPaint)
        canvas.drawText("UNIT (AED)", 385f, y + 16f, thPaint)
        canvas.drawText("TOTAL (AED)", 475f, y + 16f, thPaint)
        y += 24f

        items.forEachIndexed { idx, item ->
            if (idx % 2 == 1) {
                canvas.drawRect(margin, y, pageWidth - margin, y + 22f, softBgPaint)
            }
            canvas.drawText(item.productName.take(44), margin + 8f, y + 15f, bodyPaint)
            canvas.drawText(item.quantity.toString(), 330f, y + 15f, bodyPaint)
            canvas.drawText(String.format(Locale.US, "%.2f", item.unitPriceAed), 385f, y + 15f, bodyPaint)
            canvas.drawText(String.format(Locale.US, "%.2f", item.lineTotalAed), 475f, y + 15f, bodyPaint)
            canvas.drawLine(margin, y + 22f, pageWidth - margin, y + 22f, linePaint)
            y += 22f
        }

        // Totals Summary Box
        y += 20f
        val sumLeft = 320f
        fun drawTotalLine(label: String, value: String, paint: Paint = bodyPaint) {
            canvas.drawText(label, sumLeft, y, paint)
            val vw = paint.measureText(value)
            canvas.drawText(value, pageWidth - margin - vw, y, paint)
            y += 18f
        }

        drawTotalLine("Subtotal:", String.format(Locale.US, "AED %.2f", invoice.subtotalAed))
        if (invoice.discountAed > 0.0) {
            drawTotalLine("Discount:", String.format(Locale.US, "-AED %.2f", invoice.discountAed))
        }
        if (invoice.deliveryChargeAed > 0.0) {
            drawTotalLine("Delivery Charge:", String.format(Locale.US, "AED %.2f", invoice.deliveryChargeAed))
        }
        drawTotalLine("Taxable Amount:", String.format(Locale.US, "AED %.2f", invoice.taxableAmountAed))
        drawTotalLine(
            String.format(Locale.US, "UAE VAT (%.1f%%):", invoice.vatRatePercent),
            String.format(Locale.US, "AED %.2f", invoice.vatAmountAed)
        )
        canvas.drawLine(sumLeft, y - 8f, pageWidth - margin, y - 8f, linePaint)
        y += 6f
        drawTotalLine("GRAND TOTAL:", String.format(Locale.US, "AED %.2f", invoice.grandTotalAed), totalHighlightPaint)
        drawTotalLine("Amount Paid:", String.format(Locale.US, "AED %.2f", invoice.paidAmountAed), bodyPaint)
        drawTotalLine("Balance Due:", String.format(Locale.US, "AED %.2f", invoice.balanceDueAed), boldPaint)

        // Footer
        val footerY = pageHeight - 54f
        canvas.drawLine(margin, footerY - 12f, pageWidth - margin, footerY - 12f, linePaint)
        canvas.drawText(
            "Issued by ${invoice.createdBy}  •  Currency: AED  •  UAE VAT Compliant Document",
            margin,
            footerY + 4f,
            mutedPaint
        )
        canvas.drawText(
            "C&A GAS — LPG & Industrial Gas Distribution, Umm Al Quwain, UAE",
            margin,
            footerY + 18f,
            mutedPaint
        )

        pdf.finishPage(page)
        pdf.writeTo(outputStream)
        pdf.close()
    }
}
