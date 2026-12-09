package com.example.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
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
    val leftText: String? = null,
    val rightText: String? = null,
    val isDivider: Boolean = false,
    val isDoubleDivider: Boolean = false,
    val bold: Boolean = false,
    val large: Boolean = false,
    val align: ReceiptAlign = ReceiptAlign.LEFT
)

object Receipt58mmPrinter {
    // 58mm thermal paper width: 58 / 25.4 * 1000 = 2283 mils, 58 / 25.4 * 72 = 164 pts
    private const val PAPER_WIDTH_MM_MILS = 2283
    private const val PAPER_WIDTH_PTS = 164
    private const val COLS_58MM = 32
    private const val HORIZONTAL_MARGIN_PTS = 10f
    private const val TOP_MARGIN_PTS = 10f
    private const val BOTTOM_MARGIN_PTS = 12f
    private const val CUSTOM_MEDIA_PREFIX = "SAWITNIAGA_58MM_"

    fun buildReceiptLines(order: Order): List<ReceiptLine> {
        val divider = "-".repeat(COLS_58MM)
        val doubleDivider = "- ".repeat(COLS_58MM / 2)
        val dateTime = Formatters.formatOrderDateTime(order.createdAt).ifBlank { "-" }

        return buildList {
            add(ReceiptLine("SAWITNIAGA", bold = true, large = true, align = ReceiptAlign.CENTER))
            add(ReceiptLine("Nota Order Minyak Goreng", align = ReceiptAlign.CENTER))
            add(ReceiptLine(text = doubleDivider, isDoubleDivider = true))
            add(
                ReceiptLine(
                    text = twoColumn("No Order", order.orderCode),
                    leftText = "No Order",
                    rightText = order.orderCode,
                    bold = true
                )
            )
            add(
                ReceiptLine(
                    text = twoColumn("Tanggal", dateTime),
                    leftText = "Tanggal",
                    rightText = dateTime
                )
            )
            add(
                ReceiptLine(
                    text = twoColumn("Status", order.status.uppercase()),
                    leftText = "Status",
                    rightText = order.status.uppercase()
                )
            )
            add(
                ReceiptLine(
                    text = twoColumn("Bayar", order.paymentMethod),
                    leftText = "Bayar",
                    rightText = order.paymentMethod
                )
            )
            add(ReceiptLine(text = divider, isDivider = true))
            add(ReceiptLine("Pelanggan:", bold = true))
            wrapText(
                if (order.storeName.isNotEmpty()) "${order.customerName} (${order.storeName})"
                else order.customerName
            ).forEach { add(ReceiptLine(it)) }
            if (order.phone.isNotBlank()) {
                wrapText("HP: ${order.phone}").forEach { add(ReceiptLine(it)) }
            }
            if (order.address.isNotBlank()) {
                wrapText("Alamat: ${order.address}").forEach { add(ReceiptLine(it)) }
            }
            add(ReceiptLine(text = divider, isDivider = true))
            add(ReceiptLine("RINCIAN ITEM", bold = true))
            order.items.forEach { item ->
                wrapText(item.productName).forEach { line ->
                    add(ReceiptLine(line, bold = true))
                }
                val qtyPrice = "${item.qty} x ${Formatters.formatRupiah(item.unitPrice)}"
                val subtotal = Formatters.formatRupiah(item.subtotal)
                add(
                    ReceiptLine(
                        text = twoColumn(qtyPrice, subtotal),
                        leftText = qtyPrice,
                        rightText = subtotal
                    )
                )
            }
            add(ReceiptLine(text = divider, isDivider = true))
            val volumeText = "${Formatters.formatLiters(order.totalLiters)} L"
            add(
                ReceiptLine(
                    text = twoColumn("Total Volume", volumeText),
                    leftText = "Total Volume",
                    rightText = volumeText
                )
            )
            val totalBayarText = Formatters.formatRupiah(order.totalAmount)
            add(
                ReceiptLine(
                    text = twoColumn("TOTAL BAYAR", totalBayarText),
                    leftText = "TOTAL BAYAR",
                    rightText = totalBayarText,
                    bold = true,
                    large = true
                )
            )
            if (order.notes.isNotBlank()) {
                add(ReceiptLine(text = divider, isDivider = true))
                wrapText("Catatan: ${order.notes}").forEach { add(ReceiptLine(it)) }
            }
            add(ReceiptLine(text = doubleDivider, isDoubleDivider = true))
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
        val heightMils = ((contentHeightPts / 72f) * 1000f).roundToInt().coerceAtLeast(1000)

        val mediaSize58mm = PrintAttributes.MediaSize(
            "${CUSTOM_MEDIA_PREFIX}${heightMils}",
            "Thermal 58mm (${heightMils / 100}mm)",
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

    private fun lineStepPts(line: ReceiptLine): Float = when {
        line.isDoubleDivider -> 8.5f
        line.isDivider -> 7.5f
        line.large -> 12.5f
        else -> 9.8f
    }

    private fun estimateHeightPts(lines: List<ReceiptLine>): Int {
        var y = TOP_MARGIN_PTS + 7.5f
        lines.forEach { line ->
            y += lineStepPts(line)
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
        private var renderScale = 1f
        private var sideMarginPts = HORIZONTAL_MARGIN_PTS
        private var topMarginPts = TOP_MARGIN_PTS
        private var bottomMarginPts = BOTTOM_MARGIN_PTS
        private var pageSlices: List<IntRange> = listOf(lines.indices)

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
            val margins = newAttributes.minMargins
            val minLeftPts = margins?.let { (it.leftMils / 1000f) * 72f } ?: 0f
            val minRightPts = margins?.let { (it.rightMils / 1000f) * 72f } ?: 0f
            val minTopPts = margins?.let { (it.topMils / 1000f) * 72f } ?: 0f
            val minBottomPts = margins?.let { (it.bottomMils / 1000f) * 72f } ?: 0f

            val isCustom58mm = media == null || media.id.startsWith(CUSTOM_MEDIA_PREFIX)

            if (isCustom58mm) {
                pageWidthPts = PAPER_WIDTH_PTS
                renderScale = 1f
                sideMarginPts = maxOf(HORIZONTAL_MARGIN_PTS, minLeftPts, minRightPts)
                topMarginPts = maxOf(TOP_MARGIN_PTS, minTopPts)
                bottomMarginPts = maxOf(BOTTOM_MARGIN_PTS, minBottomPts)
                pageHeightPts = contentHeightPts
                pageSlices = listOf(lines.indices)
            } else {
                pageWidthPts = ((media!!.widthMils / 1000f) * 72f).roundToInt().coerceAtLeast(120)
                val requestedHeightPts = ((media.heightMils / 1000f) * 72f).roundToInt().coerceAtLeast(200)

                val targetReceiptWidth = if (pageWidthPts <= 260) {
                    pageWidthPts.toFloat()
                } else {
                    (pageWidthPts - 48f).coerceAtMost(320f)
                }
                renderScale = (targetReceiptWidth / PAPER_WIDTH_PTS.toFloat()).coerceIn(0.75f, 1.95f)
                sideMarginPts = maxOf(HORIZONTAL_MARGIN_PTS * renderScale, minLeftPts, minRightPts)
                topMarginPts = maxOf(TOP_MARGIN_PTS * renderScale, minTopPts)
                bottomMarginPts = maxOf(BOTTOM_MARGIN_PTS * renderScale, minBottomPts)

                pageHeightPts = requestedHeightPts
                pageSlices = computePageSlices(pageHeightPts)
            }

            val info = PrintDocumentInfo.Builder("nota_58mm.pdf")
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(pageSlices.size)
                .build()

            callback.onLayoutFinished(info, true)
        }

        private fun computePageSlices(maxPageHeightPts: Int): List<IntRange> {
            if (lines.isEmpty()) return listOf(IntRange.EMPTY)
            val usableBottomY = maxPageHeightPts - bottomMarginPts
            val slices = mutableListOf<IntRange>()
            var startIdx = 0
            var y = topMarginPts + (7.5f * renderScale)

            for (i in lines.indices) {
                val step = lineStepPts(lines[i]) * renderScale
                if (i > startIdx && y + step > usableBottomY) {
                    slices.add(startIdx until i)
                    startIdx = i
                    y = topMarginPts + (7.5f * renderScale)
                }
                y += step
            }
            if (startIdx < lines.size) {
                slices.add(startIdx until lines.size)
            }
            return slices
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
                val writtenPages = mutableListOf<PageRange>()
                pageSlices.forEachIndexed { pageIndex, lineRange ->
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onWriteCancelled()
                        return
                    }
                    if (isPageInRanges(pageIndex, pages)) {
                        val pageInfo = PdfDocument.PageInfo.Builder(
                            pageWidthPts,
                            pageHeightPts,
                            pageIndex + 1
                        ).create()
                        val page = pdf.startPage(pageInfo)
                        drawReceiptPage(page.canvas, lineRange)
                        pdf.finishPage(page)
                        writtenPages.add(PageRange(pageIndex, pageIndex))
                    }
                }

                FileOutputStream(destination.fileDescriptor).use { out ->
                    pdf.writeTo(out)
                }
                callback.onWriteFinished(
                    if (writtenPages.isEmpty()) arrayOf(PageRange.ALL_PAGES) else writtenPages.toTypedArray()
                )
            } catch (e: Exception) {
                callback.onWriteFailed(e.message)
            } finally {
                pdf.close()
            }
        }

        private fun isPageInRanges(pageIndex: Int, ranges: Array<out PageRange>): Boolean {
            if (ranges.isEmpty()) return true
            return ranges.any { range ->
                range == PageRange.ALL_PAGES || (pageIndex >= range.start && pageIndex <= range.end)
            }
        }

        private fun drawReceiptPage(canvas: Canvas, lineRange: IntRange) {
            canvas.drawColor(Color.WHITE)

            val normalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = Typeface.MONOSPACE
                textSize = 7.2f * renderScale
            }
            val boldPaint = Paint(normalPaint).apply {
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            val largePaint = Paint(boldPaint).apply {
                textSize = 8.6f * renderScale
            }
            val dashedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                strokeWidth = 0.7f * renderScale
                style = Paint.Style.STROKE
                pathEffect = DashPathEffect(floatArrayOf(3f * renderScale, 2f * renderScale), 0f)
            }

            val receiptBlockWidth = if (pageWidthPts <= 260) {
                pageWidthPts.toFloat()
            } else {
                minOf(pageWidthPts.toFloat(), PAPER_WIDTH_PTS * renderScale)
            }
            val receiptOriginX = ((pageWidthPts - receiptBlockWidth) / 2f).coerceAtLeast(0f)
            val effectiveSideMargin = if (pageWidthPts <= 260) {
                sideMarginPts
            } else {
                maxOf(HORIZONTAL_MARGIN_PTS * renderScale, sideMarginPts)
            }
            val leftX = receiptOriginX + effectiveSideMargin
            val rightX = receiptOriginX + receiptBlockWidth - effectiveSideMargin
            val centerX = (leftX + rightX) / 2f
            val printableWidth = (rightX - leftX).coerceAtLeast(40f)

            var y = topMarginPts + (7.5f * renderScale)
            for (idx in lineRange) {
                val line = lines[idx]
                when {
                    line.isDoubleDivider -> {
                        val lineY = y - (2.6f * renderScale)
                        canvas.drawLine(
                            leftX,
                            lineY - (1.3f * renderScale),
                            rightX,
                            lineY - (1.3f * renderScale),
                            dashedPaint
                        )
                        canvas.drawLine(
                            leftX,
                            lineY + (1.3f * renderScale),
                            rightX,
                            lineY + (1.3f * renderScale),
                            dashedPaint
                        )
                    }
                    line.isDivider -> {
                        val lineY = y - (2.2f * renderScale)
                        canvas.drawLine(leftX, lineY, rightX, lineY, dashedPaint)
                    }
                    line.leftText != null && line.rightText != null -> {
                        val paint = when {
                            line.large -> largePaint
                            line.bold -> boldPaint
                            else -> normalPaint
                        }
                        val minGap = 6f * renderScale
                        val combinedWidth = paint.measureText(line.leftText) + minGap + paint.measureText(line.rightText)
                        if (combinedWidth > printableWidth) {
                            paint.textScaleX = (printableWidth / combinedWidth).coerceIn(0.62f, 1f)
                        }
                        paint.textAlign = Paint.Align.LEFT
                        canvas.drawText(line.leftText, leftX, y, paint)
                        paint.textAlign = Paint.Align.RIGHT
                        canvas.drawText(line.rightText, rightX, y, paint)
                        paint.textScaleX = 1f
                    }
                    line.align == ReceiptAlign.CENTER -> {
                        val paint = when {
                            line.large -> largePaint
                            line.bold -> boldPaint
                            else -> normalPaint
                        }
                        val width = paint.measureText(line.text)
                        if (width > printableWidth) {
                            paint.textScaleX = (printableWidth / width).coerceIn(0.62f, 1f)
                        }
                        paint.textAlign = Paint.Align.CENTER
                        canvas.drawText(line.text, centerX, y, paint)
                        paint.textScaleX = 1f
                    }
                    else -> {
                        val paint = when {
                            line.large -> largePaint
                            line.bold -> boldPaint
                            else -> normalPaint
                        }
                        val width = paint.measureText(line.text)
                        if (width > printableWidth) {
                            paint.textScaleX = (printableWidth / width).coerceIn(0.62f, 1f)
                        }
                        paint.textAlign = Paint.Align.LEFT
                        canvas.drawText(line.text, leftX, y, paint)
                        paint.textScaleX = 1f
                    }
                }
                y += lineStepPts(line) * renderScale
            }
        }
    }
}
