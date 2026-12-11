package com.ashis1952.supplyscan.core.pdf

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.ashis1952.supplyscan.data.model.B2BOrder
import com.ashis1952.supplyscan.data.model.CompanyProfile
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object InvoicePdfGenerator {

    fun generateAndOpenInvoicePdf(
        context: Context,
        company: CompanyProfile?,
        order: B2BOrder
    ): Result<File> = runCatching {
        val pdfDocument = PdfDocument()
        // A4 Size: 595 x 842 points
        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f
        val contentRight = pageWidth - margin

        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        val headerBgPaint = Paint().apply {
            color = Color.parseColor("#0F766E")
            style = Paint.Style.FILL
        }
        val companyTitlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val headerSubPaint = Paint().apply {
            color = Color.parseColor("#E0F2FE")
            textSize = 9.5f
            isAntiAlias = true
        }
        val titleBoldPaint = Paint().apply {
            color = Color.BLACK
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val boldPaint = Paint().apply {
            color = Color.BLACK
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val regularPaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 9.5f
            isAntiAlias = true
        }
        val rightBoldPaint = Paint(boldPaint).apply {
            textAlign = Paint.Align.RIGHT
        }
        val rightRegularPaint = Paint(regularPaint).apply {
            textAlign = Paint.Align.RIGHT
        }
        val linePaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 1f
            style = Paint.Style.STROKE
        }
        val tableHeaderBg = Paint().apply {
            color = Color.parseColor("#F1F5F9")
            style = Paint.Style.FILL
        }

        // Top Company Banner
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 86f, headerBgPaint)
        val compName = company?.companyName?.ifBlank { "SupplyScan B2B Enterprise" } ?: "SupplyScan B2B Enterprise"
        canvas.drawText(compName, margin, 36f, companyTitlePaint)
        canvas.drawText(
            "Company ID: ${order.companyId}  |  ${company?.address?.ifBlank { "B2B Distribution Division" } ?: "B2B Distribution Division"}",
            margin,
            56f,
            headerSubPaint
        )
        if (!company?.binNumber.isNullOrBlank()) {
            canvas.drawText("BIN / VAT Reg: ${company?.binNumber}", margin, 72f, headerSubPaint)
        }

        var y = 115f
        canvas.drawText("SALES INVOICE / DELIVERY CHALLAN", margin, y, titleBoldPaint)
        canvas.drawText("Status: ${order.status}", contentRight, y, rightBoldPaint)

        y += 12f
        canvas.drawLine(margin, y, contentRight, y, linePaint)

        // Bill To & Invoice Metadata
        y += 22f
        val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(order.createdAt))
        canvas.drawText("Bill To (Distributor / Dealer):", margin, y, boldPaint)
        canvas.drawText("Invoice No: ${order.invoiceNo}", contentRight, y, rightBoldPaint)

        y += 16f
        canvas.drawText(order.dealerName, margin, y, regularPaint)
        canvas.drawText("Date: $dateStr", contentRight, y, rightRegularPaint)

        y += 15f
        canvas.drawText("Territory / Area: ${order.territoryId.ifBlank { "General" }}", margin, y, regularPaint)
        canvas.drawText("Order By: ${order.placedByName}", contentRight, y, rightRegularPaint)

        y += 15f
        canvas.drawText("Phone: ${order.dealerPhone}", margin, y, regularPaint)
        if (order.approvedByName.isNotBlank()) {
            canvas.drawText("Approved By: ${order.approvedByName}", contentRight, y, rightRegularPaint)
        }

        // Itemized Table Header
        y += 26f
        canvas.drawRect(margin, y - 14f, contentRight, y + 8f, tableHeaderBg)
        canvas.drawRect(margin, y - 14f, contentRight, y + 8f, linePaint)

        val colSl = margin + 8f
        val colProduct = margin + 40f
        val colPack = margin + 270f
        val colQty = margin + 355f
        val colRate = margin + 435f
        val colTotal = contentRight - 8f

        canvas.drawText("SL", colSl, y, boldPaint)
        canvas.drawText("Product Description", colProduct, y, boldPaint)
        canvas.drawText("Pack", colPack, y, boldPaint)
        canvas.drawText("Qty", colQty, y, boldPaint)
        canvas.drawText("Rate (৳)", colRate, y, rightBoldPaint)
        canvas.drawText("Amount (৳)", colTotal, y, rightBoldPaint)

        y += 22f
        order.items.forEachIndexed { index, item ->
            canvas.drawText("${index + 1}", colSl, y, regularPaint)
            canvas.drawText(item.productName.take(36), colProduct, y, regularPaint)
            canvas.drawText(item.packSize, colPack, y, regularPaint)
            canvas.drawText("${item.quantity}", colQty, y, regularPaint)
            canvas.drawText(String.format(Locale.US, "%.2f", item.unitPrice), colRate, y, rightRegularPaint)
            canvas.drawText(String.format(Locale.US, "%.2f", item.lineTotal), colTotal, y, rightRegularPaint)

            y += 8f
            canvas.drawLine(margin, y, contentRight, y, linePaint)
            y += 16f
        }

        // Summary Totals
        y += 10f
        val summaryLabelX = contentRight - 130f
        canvas.drawText("Subtotal:", summaryLabelX, y, regularPaint)
        canvas.drawText("৳ ${String.format(Locale.US, "%.2f", order.subtotal)}", colTotal, y, rightRegularPaint)

        if (order.discountAmount > 0.0) {
            y += 18f
            canvas.drawText("Discount (${String.format(Locale.US, "%.1f", order.discountPercent)}%):", summaryLabelX, y, regularPaint)
            canvas.drawText("- ৳ ${String.format(Locale.US, "%.2f", order.discountAmount)}", colTotal, y, rightRegularPaint)
        }

        y += 22f
        canvas.drawLine(summaryLabelX - 10f, y - 14f, contentRight, y - 14f, linePaint)
        canvas.drawText("Net Payable:", summaryLabelX, y, titleBoldPaint)
        canvas.drawText("৳ ${String.format(Locale.US, "%.2f", order.netPayable)}", colTotal, y, rightBoldPaint)

        if (order.notes.isNotBlank()) {
            y += 28f
            canvas.drawText("Notes: ${order.notes}", margin, y, regularPaint)
        }

        // Signature Footer
        val sigY = pageHeight - 75f
        canvas.drawLine(margin, sigY, margin + 140f, sigY, linePaint)
        canvas.drawText("Dealer Signature", margin + 25f, sigY + 14f, regularPaint)

        canvas.drawLine(contentRight - 150f, sigY, contentRight, sigY, linePaint)
        canvas.drawText("Authorized Finance / Depot", contentRight - 135f, sigY + 14f, regularPaint)

        pdfDocument.finishPage(page)

        val outDir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val file = File(outDir, "${order.invoiceNo}_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { out ->
            pdfDocument.writeTo(out)
        }
        pdfDocument.close()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Open or Print A4 Invoice PDF"))
        file
    }
}
