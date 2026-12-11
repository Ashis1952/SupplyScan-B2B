package com.ashis1952.supplyscan.core.pdf

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.ashis1952.supplyscan.data.model.QrUnitRecord
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.FileOutputStream

object QrPdfGenerator {

    fun generateAndOpenA4StickerPdf(
        context: Context,
        companyName: String,
        qrList: List<QrUnitRecord>
    ): Result<File> = runCatching {
        if (qrList.isEmpty()) throw Exception("No QR codes available to export.")

        val pdfDocument = PdfDocument()
        // A4 Size in PostScript points (72 dpi): 595 x 842
        val pageWidth = 595
        val pageHeight = 842
        val margin = 20f
        val cols = 4
        val rows = 7
        val stickersPerPage = cols * rows

        val cellWidth = (pageWidth - 2 * margin) / cols
        val cellHeight = (pageHeight - 2 * margin) / rows

        val borderPaint = Paint().apply {
            color = Color.LTGRAY
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
            pathEffect = DashPathEffect(floatArrayOf(4f, 4f), 0f)
        }
        val titlePaint = Paint().apply {
            color = Color.BLACK
            textSize = 7.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        val subPaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 6.5f
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        val codePaint = Paint().apply {
            color = Color.BLACK
            textSize = 6f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }

        val totalPages = (qrList.size + stickersPerPage - 1) / stickersPerPage

        for (pageIndex in 0 until totalPages) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex + 1).create()
            val page = pdfDocument.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            val startIdx = pageIndex * stickersPerPage
            val endIdx = minOf(startIdx + stickersPerPage, qrList.size)

            for (i in startIdx until endIdx) {
                val localIdx = i - startIdx
                val col = localIdx % cols
                val row = localIdx / cols

                val left = margin + col * cellWidth
                val top = margin + row * cellHeight
                val right = left + cellWidth
                val bottom = top + cellHeight
                val centerX = (left + right) / 2f

                // কাটিং বর্ডার
                canvas.drawRect(left + 2f, top + 2f, right - 2f, bottom - 2f, borderPaint)

                val item = qrList[i]
                canvas.drawText(companyName.take(20), centerX, top + 12f, titlePaint)
                canvas.drawText("${item.productName.take(18)} (${item.packSize})", centerX, top + 21f, subPaint)

                val qrSize = 64
                val qrBitmap = createQrBitmap(item.qrId, qrSize)
                canvas.drawBitmap(qrBitmap, centerX - (qrSize / 2f), top + 24f, null)

                canvas.drawText(item.qrId, centerX, top + 96f, codePaint)
                canvas.drawText("Batch: ${item.batchNo} | ${item.mechanicPoints} Pts", centerX, top + 105f, subPaint)
            }

            pdfDocument.finishPage(page)
        }

        val outputDir = File(context.cacheDir, "qr_stickers").apply { mkdirs() }
        val fileName = "SupplyScan_QR_A4_${System.currentTimeMillis()}.pdf"
        val pdfFile = File(outputDir, fileName)

        FileOutputStream(pdfFile).use { out ->
            pdfDocument.writeTo(out)
        }
        pdfDocument.close()

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(viewIntent, "Print or Open A4 QR Stickers"))
        pdfFile
    }

    private fun createQrBitmap(content: String, sizePx: Int): Bitmap {
        val hints = mapOf(EncodeHintType.MARGIN to 0)
        val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565)
        for (x in 0 until sizePx) {
            for (y in 0 until sizePx) {
                bitmap.setPixel(x, y, if (bitMatrix[x, y]) Color.BLACK else Color.WHITE)
            }
        }
        return bitmap
    }
}
