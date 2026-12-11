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
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.Order
import com.example.data.model.Setoran
import com.example.ui.SetoranUiState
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
    // 58mm thermal paper width: 58mm ≈ 164pt (8pt left/right margin -> 148pt printable width)
    const val DEFAULT_REPORT_TITLE = "SAWITNIAGA"
    private const val PAPER_WIDTH_MM_MILS = 2278
    private const val PAPER_WIDTH_PTS = 164
    private const val COLS_58MM = 32
    private const val HORIZONTAL_MARGIN_PTS = 8f
    private const val TOP_MARGIN_PTS = 12f
    private const val BOTTOM_MARGIN_PTS = 16f

    fun buildReceiptLines(
        order: Order,
        reportTitle: String = DEFAULT_REPORT_TITLE
    ): List<ReceiptLine> {
        val divider = "-".repeat(COLS_58MM)
        val doubleDivider = "- ".repeat(COLS_58MM / 2)
        val dateTime = Formatters.formatOrderDateTime(order.createdAt).ifBlank { "-" }
        val resolvedTitle = reportTitle.trim().ifEmpty { DEFAULT_REPORT_TITLE }

        return buildList {
            add(ReceiptLine(resolvedTitle, bold = true, large = true, align = ReceiptAlign.CENTER))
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
            val customerDisplay = if (order.storeName.isNotEmpty()) {
                "${order.customerName} (${order.storeName})"
            } else {
                order.customerName
            }.ifBlank { "-" }
            if ("Pelanggan".length + 1 + customerDisplay.length <= COLS_58MM) {
                add(
                    ReceiptLine(
                        text = twoColumn("Pelanggan", customerDisplay),
                        leftText = "Pelanggan",
                        rightText = customerDisplay
                    )
                )
            } else {
                wrapText("Pelanggan: $customerDisplay").forEach { add(ReceiptLine(it)) }
            }
            val cleanPhone = order.phone.trim()
            if (cleanPhone.isNotEmpty()) {
                if ("HP".length + 1 + cleanPhone.length <= COLS_58MM) {
                    add(
                        ReceiptLine(
                            text = twoColumn("HP", cleanPhone),
                            leftText = "HP",
                            rightText = cleanPhone
                        )
                    )
                } else {
                    wrapText("HP: $cleanPhone").forEach { add(ReceiptLine(it)) }
                }
            }
            val cleanAddress = order.address.trim()
            if (cleanAddress.isNotEmpty()) {
                if ("Alamat".length + 1 + cleanAddress.length <= COLS_58MM) {
                    add(
                        ReceiptLine(
                            text = twoColumn("Alamat", cleanAddress),
                            leftText = "Alamat",
                            rightText = cleanAddress
                        )
                    )
                } else {
                    wrapText("Alamat: $cleanAddress").forEach { add(ReceiptLine(it)) }
                }
            }
            add(
                ReceiptLine(
                    text = twoColumn("Bayar", order.paymentMethod),
                    leftText = "Bayar",
                    rightText = order.paymentMethod
                )
            )
            add(ReceiptLine(text = divider, isDivider = true))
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

    fun buildSetoranReceiptLines(
        setoran: Setoran,
        reportTitle: String = DEFAULT_REPORT_TITLE
    ): List<ReceiptLine> {
        val divider = "-".repeat(COLS_58MM)
        val doubleDivider = "- ".repeat(COLS_58MM / 2)
        val resolvedTitle = reportTitle.trim().ifEmpty { DEFAULT_REPORT_TITLE }
        val statusLabel = if (setoran.status == "terverifikasi") "TERVERIFIKASI" else "MENUNGGU"
        val dateLabel = setoran.depositDate.ifBlank {
            Formatters.formatOrderDateTime(setoran.createdAt).ifBlank { "-" }
        }

        return buildList {
            add(ReceiptLine(resolvedTitle, bold = true, large = true, align = ReceiptAlign.CENTER))
            add(ReceiptLine("Bukti Setoran Kas / Dana", align = ReceiptAlign.CENTER))
            add(ReceiptLine(text = doubleDivider, isDoubleDivider = true))
            add(
                ReceiptLine(
                    text = twoColumn("No Setor", setoran.depositCode),
                    leftText = "No Setor",
                    rightText = setoran.depositCode,
                    bold = true
                )
            )
            add(
                ReceiptLine(
                    text = twoColumn("Tanggal", dateLabel),
                    leftText = "Tanggal",
                    rightText = dateLabel
                )
            )
            add(
                ReceiptLine(
                    text = twoColumn("Status", statusLabel),
                    leftText = "Status",
                    rightText = statusLabel
                )
            )
            add(
                ReceiptLine(
                    text = twoColumn("Metode", setoran.method),
                    leftText = "Metode",
                    rightText = setoran.method
                )
            )
            add(ReceiptLine(text = divider, isDivider = true))
            add(ReceiptLine("Penyetor:", bold = true))
            wrapText(setoran.depositorName.ifBlank { "-" }).forEach { add(ReceiptLine(it)) }
            if (setoran.referenceNo.isNotBlank()) {
                wrapText("Ref: ${setoran.referenceNo}").forEach { add(ReceiptLine(it)) }
            }
            add(ReceiptLine(text = divider, isDivider = true))
            val amountText = Formatters.formatRupiah(setoran.amount)
            add(
                ReceiptLine(
                    text = twoColumn("TOTAL SETOR", amountText),
                    leftText = "TOTAL SETOR",
                    rightText = amountText,
                    bold = true,
                    large = true
                )
            )
            if (setoran.notes.isNotBlank()) {
                add(ReceiptLine(text = divider, isDivider = true))
                wrapText("Catatan: ${setoran.notes}").forEach { add(ReceiptLine(it)) }
            }
            add(ReceiptLine(text = doubleDivider, isDoubleDivider = true))
            add(ReceiptLine("Bukti setoran sah", align = ReceiptAlign.CENTER))
            add(ReceiptLine("Dicetak: ${Formatters.todayIsoDate()}", align = ReceiptAlign.CENTER))
        }
    }

    fun buildOrderSetoranReceiptLines(
        order: Order,
        matchedSetorans: List<Setoran>,
        reportTitle: String = DEFAULT_REPORT_TITLE
    ): List<ReceiptLine> {
        val divider = "-".repeat(COLS_58MM)
        val doubleDivider = "- ".repeat(COLS_58MM / 2)
        val resolvedTitle = reportTitle.trim().ifEmpty { DEFAULT_REPORT_TITLE }
        val dateTime = Formatters.formatOrderDateTime(order.createdAt).ifBlank { "-" }
        val sudahDisetor = matchedSetorans.sumOf { it.amount }
        val pendingAmount = matchedSetorans.filter { it.status != "terverifikasi" }.sumOf { it.amount }
        val sisaBelumSetor = (order.totalBuyAmount - sudahDisetor).coerceAtLeast(0)

        return buildList {
            add(ReceiptLine(resolvedTitle, bold = true, large = true, align = ReceiptAlign.CENTER))
            add(ReceiptLine("Nota Setoran Per Order", align = ReceiptAlign.CENTER))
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
            if (order.items.isNotEmpty()) {
                add(ReceiptLine(text = divider, isDivider = true))
                add(ReceiptLine("DETAIL ITEM", bold = true)) /* DETAIL ITEM */
                order.items.forEach { item ->
                    wrapText(item.productName.ifBlank { "-" }).forEach { line ->
                        add(ReceiptLine(line, bold = true))
                    }
                    val qtyPrice = "${item.qty} x ${Formatters.formatRupiah(item.unitBuyPrice)}"
                    val buySubtotalText = Formatters.formatRupiah(item.buySubtotal)
                    add(
                        ReceiptLine(
                            text = twoColumn(qtyPrice, buySubtotalText),
                            leftText = qtyPrice,
                            rightText = buySubtotalText
                        )
                    )
                }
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
            val wajibText = Formatters.formatRupiah(order.totalBuyAmount)
            val sudahText = Formatters.formatRupiah(sudahDisetor)
            val sisaText = Formatters.formatRupiah(sisaBelumSetor)
            add(
                ReceiptLine(
                    text = twoColumn("Wajib Setor", wajibText),
                    leftText = "Wajib Setor",
                    rightText = wajibText
                )
            )
            add(
                ReceiptLine(
                    text = twoColumn("Sudah Disetor", sudahText),
                    leftText = "Sudah Disetor",
                    rightText = sudahText,
                    bold = true
                )
            )
            if (pendingAmount > 0) {
                val pendingText = Formatters.formatRupiah(pendingAmount)
                add(
                    ReceiptLine(
                        text = twoColumn("Menunggu Verif", pendingText),
                        leftText = "Menunggu Verif",
                        rightText = pendingText
                    )
                )
            }
            add(
                ReceiptLine(
                    text = twoColumn("SISA SETOR", sisaText),
                    leftText = "SISA SETOR",
                    rightText = sisaText,
                    bold = true,
                    large = true
                )
            )
            if (matchedSetorans.isNotEmpty()) {
                add(ReceiptLine(text = divider, isDivider = true))
                wrapText("Ref: ${matchedSetorans.joinToString(", ") { it.depositCode }}")
                    .forEach { add(ReceiptLine(it)) }
            }
            add(ReceiptLine(text = doubleDivider, isDoubleDivider = true))
            add(ReceiptLine("Dicetak: ${Formatters.todayIsoDate()}", align = ReceiptAlign.CENTER))
        }
    }

    fun buildSetoranSummaryReceiptLines(
        state: SetoranUiState,
        reportTitle: String = DEFAULT_REPORT_TITLE
    ): List<ReceiptLine> {
        val divider = "-".repeat(COLS_58MM)
        val doubleDivider = "- ".repeat(COLS_58MM / 2)
        val resolvedTitle = reportTitle.trim().ifEmpty { DEFAULT_REPORT_TITLE }
        val totalSudahDisetor = state.totalSetoranVerified + state.totalSetoranPending
        val periodeLabel = when {
            state.startDateIso != null && state.endDateIso != null -> {
                if (state.startDateIso == state.endDateIso) {
                    Formatters.formatIsoDateIndonesian(state.startDateIso)
                } else {
                    "${Formatters.formatIsoDateIndonesian(state.startDateIso)} - ${Formatters.formatIsoDateIndonesian(state.endDateIso)}"
                }
            }
            state.period == "hari_ini" -> "Hari Ini"
            state.period == "minggu_ini" -> "7 Hari"
            state.period == "bulan_ini" -> "Bulan Ini"
            else -> "Semua"
        }

        return buildList {
            add(ReceiptLine(resolvedTitle, bold = true, large = true, align = ReceiptAlign.CENTER))
            add(ReceiptLine("Rekap Setoran Order", align = ReceiptAlign.CENTER))
            add(ReceiptLine(text = doubleDivider, isDoubleDivider = true))
            if ("Periode".length + 1 + periodeLabel.length <= COLS_58MM) {
                add(
                    ReceiptLine(
                        text = twoColumn("Periode", periodeLabel),
                        leftText = "Periode",
                        rightText = periodeLabel
                    )
                )
            } else {
                wrapText("Periode: $periodeLabel").forEach { add(ReceiptLine(it)) }
            }
            add(
                ReceiptLine(
                    text = twoColumn("Tanggal", Formatters.formatIsoDateIndonesian(Formatters.todayIsoDate())),
                    leftText = "Tanggal",
                    rightText = Formatters.formatIsoDateIndonesian(Formatters.todayIsoDate())
                )
            )
            val orderCountText = "${state.completedOrders.size} Order"
            add(
                ReceiptLine(
                    text = twoColumn("Order Selesai", orderCountText),
                    leftText = "Order Selesai",
                    rightText = orderCountText
                )
            )
            add(ReceiptLine(text = divider, isDivider = true))
            val wajibText = Formatters.formatRupiah(state.completedBuyAmount)
            val sudahText = Formatters.formatRupiah(totalSudahDisetor)
            val verifText = Formatters.formatRupiah(state.totalSetoranVerified)
            val sisaText = Formatters.formatRupiah(state.belumDisetor)
            add(
                ReceiptLine(
                    text = twoColumn("Wajib Setor", wajibText),
                    leftText = "Wajib Setor",
                    rightText = wajibText
                )
            )
            add(
                ReceiptLine(
                    text = twoColumn("Sudah Disetor", sudahText),
                    leftText = "Sudah Disetor",
                    rightText = sudahText,
                    bold = true
                )
            )
            add(
                ReceiptLine(
                    text = twoColumn("Terverifikasi", verifText),
                    leftText = "Terverifikasi",
                    rightText = verifText
                )
            )
            if (state.totalSetoranPending > 0) {
                val pendingText = Formatters.formatRupiah(state.totalSetoranPending)
                add(
                    ReceiptLine(
                        text = twoColumn("Menunggu Verif", pendingText),
                        leftText = "Menunggu Verif",
                        rightText = pendingText
                    )
                )
            }
            add(ReceiptLine(text = divider, isDivider = true))
            add(
                ReceiptLine(
                    text = twoColumn("BELUM DISETOR", sisaText),
                    leftText = "BELUM DISETOR",
                    rightText = sisaText,
                    bold = true,
                    large = true
                )
            )
            add(ReceiptLine(text = divider, isDivider = true))
            add(ReceiptLine("RIWAYAT SETORAN (${state.list.size})", bold = true))
            if (state.list.isEmpty()) {
                add(ReceiptLine("Belum ada riwayat setoran."))
            } else {
                state.list.forEachIndexed { index, setoran ->
                    val amountText = Formatters.formatRupiah(setoran.amount)
                    val dateIso = setoran.depositDate.trim().take(10).takeIf {
                        Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(it)
                    } ?: Formatters.orderDateIsoUtc7(setoran.createdAt)
                    val dateLabel = dateIso?.let { Formatters.formatCompactIsoDate(it) }
                        ?: setoran.depositDate.ifBlank { "-" }
                    val depositorLabel = setoran.depositorName.ifBlank { "-" }
                    val methodLabel = setoran.method.ifBlank { "-" }
                    val leftInfo = "$dateLabel $depositorLabel"
                    add(
                        ReceiptLine(
                            text = twoColumn(leftInfo, amountText),
                            leftText = leftInfo,
                            rightText = amountText,
                            bold = true
                        )
                    )
                    add(
                        ReceiptLine(
                            text = twoColumn("", methodLabel),
                            leftText = "",
                            rightText = methodLabel
                        )
                    )
                    if (index < state.list.lastIndex) {
                        add(ReceiptLine(text = divider, isDivider = true))
                    }
                }
            }
            add(ReceiptLine(text = doubleDivider, isDoubleDivider = true))
            add(ReceiptLine("Dicetak: ${Formatters.formatIsoDateIndonesian(Formatters.todayIsoDate())}", align = ReceiptAlign.CENTER))
        }
    }

    fun buildPlainTextReceipt(
        order: Order,
        reportTitle: String = DEFAULT_REPORT_TITLE
    ): String = buildPlainTextLines(buildReceiptLines(order, reportTitle))

    fun buildPlainTextLines(lines: List<ReceiptLine>): String {
        return lines.joinToString(separator = "\n") { line ->
            if (line.align == ReceiptAlign.CENTER && line.text.length < COLS_58MM) {
                val padLeft = (COLS_58MM - line.text.length) / 2
                " ".repeat(padLeft) + line.text
            } else {
                line.text
            }
        }
    }

    fun printOrderReceipt58mm(
        context: Context,
        order: Order,
        reportTitle: String = DEFAULT_REPORT_TITLE
    ) {
        val lines = buildReceiptLines(order, reportTitle)
        printLines58mm(context, lines, "Nota_${order.orderCode}_58mm")
    }

    fun printLines58mm(
        context: Context,
        lines: List<ReceiptLine>,
        jobName: String
    ) {
        val activity = context.findActivity() ?: context
        val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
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

        val monoTypeface = runCatching {
            ResourcesCompat.getFont(activity, R.font.roboto_mono)
        }.getOrNull() ?: Typeface.MONOSPACE
        printManager.print(
            jobName,
            Receipt58mmPrintAdapter(lines, contentHeightPts, monoTypeface),
            attributes
        )
    }

    fun shareOrderReceiptText(
        context: Context,
        order: Order,
        reportTitle: String = DEFAULT_REPORT_TITLE
    ) {
        shareLinesText(context, buildReceiptLines(order, reportTitle), "Nota ${order.orderCode}")
    }

    fun shareLinesText(
        context: Context,
        lines: List<ReceiptLine>,
        subject: String
    ) {
        val receiptText = buildPlainTextLines(lines)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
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
        line.large -> 12.2f
        else -> 10.2f
    }

    private fun estimateHeightPts(lines: List<ReceiptLine>): Int {
        var y = TOP_MARGIN_PTS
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
        private val contentHeightPts: Int,
        private val monoTypeface: Typeface
    ) : PrintDocumentAdapter() {

        private var pageWidthPts = PAPER_WIDTH_PTS
        private var pageHeightPts = contentHeightPts
        private var minMarginLeftPts = 0f
        private var minMarginRightPts = 0f
        private var minMarginTopPts = 0f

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
            minMarginLeftPts = ((margins?.leftMils ?: 0) / 1000f) * 72f
            minMarginRightPts = ((margins?.rightMils ?: 0) / 1000f) * 72f
            minMarginTopPts = ((margins?.topMils ?: 0) / 1000f) * 72f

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

        private fun drawSymmetricDashedLine(
            canvas: Canvas,
            leftX: Float,
            rightX: Float,
            y: Float,
            basePaint: Paint
        ) {
            val span = (rightX - leftX).coerceAtLeast(10f)
            val dash = 3f
            val nominalGap = 2f
            val dashCount = ((span + nominalGap) / (dash + nominalGap)).roundToInt().coerceAtLeast(2)
            val actualGap = ((span - dashCount * dash) / (dashCount - 1)).coerceAtLeast(0.8f)
            val paint = Paint(basePaint).apply {
                pathEffect = DashPathEffect(floatArrayOf(dash, actualGap), 0f)
            }
            canvas.drawLine(leftX, y, rightX, y, paint)
        }

        private fun drawReceipt(canvas: Canvas) {
            canvas.drawColor(Color.WHITE)

            val receiptWidth = if (pageWidthPts <= 220) {
                pageWidthPts.toFloat()
            } else {
                minOf(pageWidthPts, PAPER_WIDTH_PTS).toFloat()
            }
            val receiptOriginX = ((pageWidthPts - receiptWidth) / 2f).coerceAtLeast(0f)
            val symmetricMargin = maxOf(
                HORIZONTAL_MARGIN_PTS,
                minMarginLeftPts - receiptOriginX,
                minMarginRightPts - receiptOriginX
            ).coerceAtMost((receiptWidth - 60f) / 2f)
            val leftX = receiptOriginX + symmetricMargin
            val rightX = receiptOriginX + receiptWidth - symmetricMargin
            val centerX = (leftX + rightX) / 2f
            val printableWidth = (rightX - leftX).coerceAtLeast(40f)

            val probePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = monoTypeface
                textSize = 10f
            }
            val refWidth32 = probePaint.measureText("M".repeat(COLS_58MM)).coerceAtLeast(100f)
            val fittedNormalSize = (10f * (printableWidth / refWidth32)).coerceIn(6.5f, 9.5f)
            val fittedLargeSize = (fittedNormalSize * 1.12f).coerceIn(7.4f, 10.6f)

            val normalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = monoTypeface
                textSize = fittedNormalSize
            }
            val boldPaint = Paint(normalPaint).apply {
                typeface = Typeface.create(monoTypeface, Typeface.BOLD)
            }
            val largePaint = Paint(boldPaint).apply {
                textSize = fittedLargeSize
            }
            val dashedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                strokeWidth = 0.7f
                style = Paint.Style.STROKE
            }

            var y = maxOf(TOP_MARGIN_PTS, minMarginTopPts) + fittedNormalSize
            lines.forEach { line ->
                when {
                    line.isDoubleDivider -> {
                        val lineY = y - 2.6f
                        drawSymmetricDashedLine(canvas, leftX, rightX, lineY - 1.3f, dashedPaint)
                        drawSymmetricDashedLine(canvas, leftX, rightX, lineY + 1.3f, dashedPaint)
                    }
                    line.isDivider -> {
                        val lineY = y - 2.2f
                        drawSymmetricDashedLine(canvas, leftX, rightX, lineY, dashedPaint)
                    }
                    line.leftText != null && line.rightText != null -> {
                        val paint = when {
                            line.large -> largePaint
                            line.bold -> boldPaint
                            else -> normalPaint
                        }
                        val minGap = 4f
                        val rightWidth = paint.measureText(line.rightText)
                        val maxLeftWidth = (printableWidth - minGap - rightWidth)
                            .coerceAtLeast(printableWidth * 0.45f)
                        val leftWidth = paint.measureText(line.leftText)
                        if (leftWidth > maxLeftWidth) {
                            val leftPaint = Paint(paint).apply {
                                val ratio = (maxLeftWidth / leftWidth).coerceIn(0.50f, 1f)
                                if (ratio < 0.82f) {
                                    textSize = (paint.textSize * (ratio / 0.85f)).coerceAtLeast(4.8f)
                                    textScaleX = 0.85f
                                } else {
                                    textScaleX = ratio
                                }
                            }
                            leftPaint.textAlign = Paint.Align.LEFT
                            canvas.drawText(line.leftText, leftX, y, leftPaint)
                        } else {
                            paint.textAlign = Paint.Align.LEFT
                            canvas.drawText(line.leftText, leftX, y, paint)
                        }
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
                y += lineStepPts(line)
            }
        }
    }
}
