package com.senabar.pos.core.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

object KesFormatter {
  val KENYA_ZONE: ZoneId = ZoneId.of("Africa/Nairobi")

  private val symbols = DecimalFormatSymbols(Locale.US).apply {
    groupingSeparator = ','
    decimalSeparator = '.'
  }

  private val dateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.US)
  private val timeOnlyFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
  private val dateOnlyFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)
  private val displayDateFormatter = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.US)
  private val receiptDatePartFormatter = DateTimeFormatter.ofPattern("yyyyMMdd", Locale.US)
  private val isoFormatter = DateTimeFormatter.ISO_OFFSET_DATE_TIME

  /**
   * Formats KES amounts cleanly: e.g. "KES 12,450.00" or "KES 12,450" when whole.
   */
  fun format(amountKes: Double, alwaysShowCents: Boolean = true): String {
    val safe = if (amountKes.isNaN() || amountKes.isInfinite()) 0.0 else amountKes
    val pattern = if (alwaysShowCents) "#,##0.00" else "#,##0.##"
    val formatter = DecimalFormat(pattern, symbols)
    return "KES ${formatter.format(safe)}"
  }

  fun formatCompact(amountKes: Double): String {
    val safe = if (amountKes.isNaN() || amountKes.isInfinite()) 0.0 else amountKes
    val isWhole = (safe * 100.0).roundToLong() % 100L == 0L
    return format(safe, alwaysShowCents = !isWhole)
  }

  fun formatQty(qty: Double): String {
    val safe = if (qty.isNaN() || qty.isInfinite()) 0.0 else qty
    val isWhole = (safe * 1000.0).roundToLong() % 1000L == 0L
    return if (isWhole) safe.roundToLong().toString() else DecimalFormat("0.##", symbols).format(safe)
  }

  fun formatTimestamp(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(KENYA_ZONE).format(dateTimeFormatter)

  fun formatTimeOnly(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(KENYA_ZONE).format(timeOnlyFormatter)

  fun formatElapsedMinutes(createdAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    val diffMinutes = ((nowMillis - createdAtMillis).coerceAtLeast(0L)) / 60_000L
    return when {
      diffMinutes < 1L -> "<1m"
      diffMinutes < 60L -> "${diffMinutes}m"
      else -> "${diffMinutes / 60L}h ${diffMinutes % 60L}m"
    }
  }

  fun formatIsoTimestamp(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(KENYA_ZONE).format(isoFormatter)

  fun todayDateKey(nowMillis: Long = System.currentTimeMillis()): String =
    Instant.ofEpochMilli(nowMillis).atZone(KENYA_ZONE).toLocalDate().format(dateOnlyFormatter)

  fun dateKeyFor(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(KENYA_ZONE).toLocalDate().format(dateOnlyFormatter)

  fun displayDate(dateKey: String): String =
    runCatching { LocalDate.parse(dateKey, dateOnlyFormatter).format(displayDateFormatter) }
      .getOrDefault(dateKey)

  fun startOfDayMillis(dateKey: String): Long =
    LocalDate.parse(dateKey, dateOnlyFormatter)
      .atStartOfDay(KENYA_ZONE)
      .toInstant()
      .toEpochMilli()

  fun endOfDayMillis(dateKey: String): Long =
    LocalDate.parse(dateKey, dateOnlyFormatter)
      .plusDays(1)
      .atStartOfDay(KENYA_ZONE)
      .toInstant()
      .toEpochMilli() - 1L

  fun generateBranchCode(branchName: String): String {
    val letters = branchName.uppercase(Locale.US).filter { it.isLetterOrDigit() }
    return when {
      letters.length >= 3 -> letters.take(3)
      letters.isNotEmpty() -> letters.padEnd(3, 'X')
      else -> "BAR"
    }
  }

  fun generateReceiptNumber(
    branchName: String,
    sequenceToday: Int,
    nowMillis: Long = System.currentTimeMillis()
  ): String {
    val code = generateBranchCode(branchName)
    val datePart = Instant.ofEpochMilli(nowMillis).atZone(KENYA_ZONE).format(receiptDatePartFormatter)
    return "$code-$datePart-${sequenceToday.toString().padStart(4, '0')}"
  }
}
