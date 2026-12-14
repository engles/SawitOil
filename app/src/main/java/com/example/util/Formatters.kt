package com.example.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

object Formatters {
    private val idLocale = Locale("id", "ID")
    private val idSymbols = DecimalFormatSymbols(idLocale).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }

    private val intFormatter = DecimalFormat("#,###", idSymbols)
    private val indonesianMonths = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
        "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
    )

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

    private val utcTimeZone: TimeZone = TimeZone.getTimeZone("UTC")
    private val utcPlus7TimeZone: TimeZone = TimeZone.getTimeZone("GMT+7")

    fun todayIsoDate(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = utcPlus7TimeZone
        }.format(Date())
    }

    fun todayIsoDateTime(): String {
        return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
            timeZone = utcPlus7TimeZone
        }.format(Date())
    }

    fun isoDateDaysAgoUtc7(daysAgo: Int): String {
        val cal = java.util.Calendar.getInstance(utcPlus7TimeZone).apply {
            add(java.util.Calendar.DAY_OF_YEAR, -daysAgo)
        }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = utcPlus7TimeZone
        }.format(cal.time)
    }

    fun nowUtcTimestamp(): String {
        return SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = utcTimeZone
        }.format(Date())
    }

    fun formatOrderDateTime(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""

        val parsedDate = parseTimestamp(trimmed) ?: return trimmed
        val cal = java.util.Calendar.getInstance(utcPlus7TimeZone).apply {
            time = parsedDate
        }
        val day = String.format(Locale.US, "%02d", cal.get(java.util.Calendar.DAY_OF_MONTH))
        val month = indonesianMonths[cal.get(java.util.Calendar.MONTH)]
        val year = cal.get(java.util.Calendar.YEAR)
        val hour = String.format(Locale.US, "%02d", cal.get(java.util.Calendar.HOUR_OF_DAY))
        val minute = String.format(Locale.US, "%02d", cal.get(java.util.Calendar.MINUTE))
        return "$day $month $year · $hour:$minute WIB"
    }

    fun orderDateIsoUtc7(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val parsedDate = parseTimestamp(trimmed)
        if (parsedDate != null) {
            return SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = utcPlus7TimeZone
            }.format(parsedDate)
        }
        val datePrefix = Regex("^(\\d{4}-\\d{2}-\\d{2})").find(trimmed)?.groupValues?.get(1)
        return datePrefix
    }

    fun millisToIsoDateUtc(millis: Long): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = utcTimeZone
        }.format(Date(millis))
    }

    fun formatIsoDateIndonesian(isoDate: String): String {
        val parts = isoDate.split("-")
        if (parts.size != 3) return isoDate
        val year = parts[0]
        val monthIdx = (parts[1].toIntOrNull() ?: 1) - 1
        val day = parts[2]
        val monthName = indonesianMonths.getOrElse(monthIdx) { parts[1] }
        return "$day $monthName $year"
    }

    fun formatCompactIsoDate(isoDate: String): String {
        val parts = isoDate.split("-")
        if (parts.size != 3) return isoDate
        val shortYear = parts[0].takeLast(2)
        return "${parts[2]}/${parts[1]}/$shortYear"
    }

    private fun parseTimestamp(input: String): Date? {
        val tzPatterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSSSSXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ssZ",
            "yyyy-MM-dd'T'HH:mm:ss.SSSSSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "EEE, dd MMM yyyy HH:mm:ss zzz"
        )
        for (pattern in tzPatterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    isLenient = false
                    if (pattern.endsWith("'Z'")) {
                        timeZone = utcTimeZone
                    }
                }
                sdf.parse(input)?.let { return it }
            } catch (_: Exception) {
            }
        }

        val utcNaivePatterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSSSS",
            "yyyy-MM-dd'T'HH:mm:ss.SSS",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss.SSS",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm",
            "dd-MM-yyyy HH:mm:ss",
            "dd-MM-yyyy HH:mm",
            "dd/MM/yyyy HH:mm:ss",
            "dd/MM/yyyy HH:mm"
        )
        for (pattern in utcNaivePatterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    isLenient = false
                    timeZone = utcTimeZone
                }
                sdf.parse(input)?.let { return it }
            } catch (_: Exception) {
            }
        }

        return null
    }
}
