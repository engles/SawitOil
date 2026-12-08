package com.example.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import com.example.data.model.Order
import java.io.FileOutputStream
import kotlin.math.roundToInt

enum class ReceiptAlign {
    LEFT,
    CENTER
}

data class ReceiptLine(
    val text: String,
    val bold: Boolean = false,
    val large: Boolean = false,
    val align: ReceiptAlign = ReceiptAlign.LEFT
)

object Receipt58mmPrinter {
    // 58mm thermal paper width: 58 / 25.4 * 1000 = 2283 mils, 58 / 25.4 * 72 = 164 pts
    private const val PAPER_WIDTH_MM_MILS = 2283
    private const val PAPER_WIDTH_PTS = 164
    private const val COLS_58MM = 32
    private const val HORIZONTAL_MARGIN_PTS = 8f
    private const val TOP_MARGIN_PTS = 10f
    private const val BOTTOM_MARGIN_PTS = 14f

    fun buildReceiptLines(order: Order): List<ReceiptLine> {
        val divider = "-".repeat(COLS_58MM)
        val doubleDivider = "=".repeat(COLS_58MM)
        val dateTime = Formatters.formatOrderDateTime(order.createdAt).ifBlank { "-" }

        return buildList {
            add(ReceiptLine("SAWITNIAGA", bold = true, large = true, align = ReceiptAlign.CENTER))
            add(ReceiptLine("Nota Order Minyak Goreng", align = ReceiptAlign.CENTER))
            add(ReceiptLine(doubleDivider))
            add(ReceiptLine(twoColumn("No Order", order.orderCode), bold = true))
            add(ReceiptLine("Tgl: $dateTime"))
            add(ReceiptLine(twoColumn("Status", order.status.uppercase())))
            add(ReceiptLine(twoColumn("Bayar", order.paymentMethod)))
            add(ReceiptLine(divider))
            add(ReceiptLine("Pelanggan:", bold = true))
            wrapText(
                if (order.storeName.isNotEmpty()) "${order.customerName} (${order.storeName})"
                else order.customerName
            ).forEach { add(ReceiptLine(it)) }
            if (order.phone.isNotBlank()) {
                wrapText("HP: ${order.phone}").forEach { add(ReceiptLine(it)) }
            }
            if (order.address.isNotBlank()) {
                wrapText("Almt: ${order.address}").forEach { add(ReceiptLine(it)) }
            }
            add(ReceiptLine(divider))
            add(ReceiptLine("RINCIAN ITEM", bold = true))
            order.items.forEach { item ->
                wrapText(item.productName).forEach { line ->
                    add(ReceiptLine(line, bold = true))
                }
                val qtyPrice = "${item.qty} x ${Formatters.formatRupiah(item.unitPrice)}"
                val subtotal = Formatters.formatRupiah(item.subtotal)
                add(ReceiptLine(twoColumn(qtyPrice, subtotal)))
            }
            add(ReceiptLine(divider))
            add(
                ReceiptLine(
                    twoColumn("Total Volume", "${Formatters.formatLiters(order.totalLiters)} L")
                )
            )
            add(
                ReceiptLine(
                    twoColumn("TOTAL BAYAR", Formatters.formatRupiah(order.totalAmount)),
                    bold = true,
                    large = true
                )
            )
            if (order.notes.isNotBlank()) {
                add(ReceiptLine(divider))
                wrapText("Catatan: ${order.notes}").forEach { add(ReceiptLine(it)) }
            }
            add(ReceiptLine(doubleDivider))
            add(ReceiptLine("Terima kasih atas pesanan Anda", align = ReceiptAlign.CENTER))
            add(ReceiptLine("Dicetak: ${Formatters.todayIsoDate()}", align = ReceiptAlign.CENTER))
        }
    }

    fun buildPlainTextReceipt(order: Order): String {
        return buildReceiptLines(order).joinToString(separator = "\n") { line ->
            if (line.align == ReceiptAlign.CENTER && line.text.length < COLS_58MM) {
                val padLeft = (COLS_58MM - line.text.length) / 2
                " ".repeat(padLeft) + line.text
            } else {
                line.text
            }
        }
    }

    fun printOrderReceipt58mm(context: Context, order: Order) {
        val activity = context.findActivity() ?: context
        val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val lines = buildReceiptLines(order)
        val contentHeightPts = estimateHeightPts(lines)
        val heightMils = ((contentHeightPts / 72f) * 1000f).roundToInt().coerceAtLeast(2400)

        val mediaSize58mm = PrintAttributes.MediaSize(
            "SAWITNIAGA_58MM",
            "Thermal 58mm",
            PAPER_WIDTH_MM_MILS,
            heightMils
        )
        val attributes = PrintAttributes.Builder()
            .setMediaSize(mediaSize58mm)
            .setColorMode(PrintAttributes.COLOR_MODE_MONOCHROME)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()

        val jobName = "Nota_${order.orderCode}_58mm"
        printManager.print(jobName, Receipt58mmPrintAdapter(lines, contentHeightPts), attributes)
    }

    fun shareOrderReceiptText(context: Context, order: Order) {
        val receiptText = buildPlainTextReceipt(order)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Nota ${order.orderCode}")
            putExtra(Intent.EXTRA_TEXT, receiptText)
        }
        val chooser = Intent.createChooser(sendIntent, "Bagikan / Kirim Nota 58mm")
        if (context !is Activity) {
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun twoColumn(left: String, right: String): String {
        val cleanLeft = left.trim()
        val cleanRight = right.trim()
        val maxLeft = (COLS_58MM - cleanRight.length - 1).coerceAtLeast(4)
        val clippedLeft = if (cleanLeft.length > maxLeft) cleanLeft.take(maxLeft) else cleanLeft
        val spaces = (COLS_58MM - clippedLeft.length - cleanRight.length).coerceAtLeast(1)
        return clippedLeft + " ".repeat(spaces) + cleanRight
    }

    private fun wrapText(text: String, maxChars: Int = COLS_58MM): List<String> {
        val cleaned = text.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isEmpty()) return emptyList()
        val result = mutableListOf<String>()
        var remaining = cleaned
        while (remaining.length > maxChars) {
            val splitAt = remaining.lastIndexOf(' ', maxChars).let { if (it <= 0) maxChars else it }
            result.add(remaining.substring(0, splitAt).trimEnd())
            remaining = remaining.substring(splitAt).trimStart()
        }
        if (remaining.isNotEmpty()) {
            result.add(remaining)
        }
        return result
    }

    private fun estimateHeightPts(lines: List<ReceiptLine>): Int {
        var y = TOP_MARGIN_PTS
        lines.forEach { line ->
            y += if (line.large) 12f else 9.5f
        }
        return (y + BOTTOM_MARGIN_PTS).roundToInt()
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    private class Receipt58mmPrintAdapter(
        private val lines: List<ReceiptLine>,
        private val contentHeightPts: Int
    ) : PrintDocumentAdapter() {

        private var pageWidthPts = PAPER_WIDTH_PTS
        private var pageHeightPts = contentHeightPts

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

            val media = newAttributes.mediaSize
            pageWidthPts = if (media != null) {
                ((media.widthMils / 1000f) * 72f).roundToInt().coerceAtLeast(PAPER_WIDTH_PTS)
            } else {
                PAPER_WIDTH_PTS
            }
            val requestedHeightPts = if (media != null) {
                ((media.heightMils / 1000f) * 72f).roundToInt()
            } else {
                contentHeightPts
            }
            pageHeightPts = maxOf(contentHeightPts, requestedHeightPts)

            val info = PrintDocumentInfo.Builder("nota_58mm.pdf")
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(1)
                .build()

            callback.onLayoutFinished(info, true)
        }

        override fun onWrite(
            pages: Array<out PageRange>,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onWriteCancelled()
                return
            }

            val pdf = PdfDocument()
            try {
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidthPts, pageHeightPts, 1).create()
                val page = pdf.startPage(pageInfo)
                drawReceipt(page.canvas)
                pdf.finishPage(page)

                FileOutputStream(destination.fileDescriptor).use { out ->
                    pdf.writeTo(out)
                }
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
                callback.onWriteFailed(e.message)
            } finally {
                pdf.close()
            }
        }

        private fun drawReceipt(canvas: Canvas) {
            canvas.drawColor(Color.WHITE)

            val normalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = Typeface.MONOSPACE
                textSize = 7.4f
            }
            val boldPaint = Paint(normalPaint).apply {
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            val largePaint = Paint(boldPaint).apply {
                textSize = 9.0f
            }

            val receiptWidth = minOf(pageWidthPts, PAPER_WIDTH_PTS).toFloat()
            val startX = ((pageWidthPts - receiptWidth) / 2f).coerceAtLeast(0f) + HORIZONTAL_MARGIN_PTS
            val centerX = ((pageWidthPts - receiptWidth) / 2f).coerceAtLeast(0f) + (receiptWidth / 2f)

            var y = TOP_MARGIN_PTS + 8f
            lines.forEach { line ->
                val paint = when {
                    line.large -> largePaint
                    line.bold -> boldPaint
                    else -> normalPaint
                }
                if (line.align == ReceiptAlign.CENTER) {
                    paint.textAlign = Paint.Align.CENTER
                    canvas.drawText(line.text, centerX, y, paint)
                } else {
                    paint.textAlign = Paint.Align.LEFT
                    canvas.drawText(line.text, startX, y, paint)
                }
                y += if (line.large) 12f else 9.5f
            }
        }
    }
}
