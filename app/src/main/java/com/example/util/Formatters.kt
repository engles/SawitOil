package com.example.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object Formatters {
    private val idSymbols = DecimalFormatSymbols(Locale("id", "ID")).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }

    private val intFormatter = DecimalFormat("#,###", idSymbols)

    fun formatRupiah(amount: Int): String = formatRupiah(amount.toLong())

    fun formatRupiah(amount: Long): String {
        val absFormatted = intFormatter.format(abs(amount))
        return if (amount < 0) "-Rp $absFormatted" else "Rp $absFormatted"
    }

    fun formatLiters(liters: Double): String {
        return if (liters % 1.0 == 0.0) {
            liters.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", liters).trimEnd('0').trimEnd('.')
        }
    }

    fun todayIsoDate(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }
}
