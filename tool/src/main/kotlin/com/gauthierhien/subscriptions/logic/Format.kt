package com.gauthierhien.subscriptions.logic

import com.gauthierhien.subscriptions.model.Subscription
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Currency
import java.util.Locale

/** Everything the screens print, in US English. */
object Format {
    private val US = Locale.US
    private val SHORT_DATE = DateTimeFormatter.ofPattern("MMM d", US)
    private val SHORT_DATE_YEAR = DateTimeFormatter.ofPattern("MMM d, yyyy", US)
    private val LONG_DATE = DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", US)

    /** Minor units of [currency] (2 when unknown): JPY has none. */
    fun fractionDigits(currency: String): Int =
        runCatching { Currency.getInstance(currency).defaultFractionDigits }.getOrNull()?.takeIf { it >= 0 } ?: 2

    /** "$9.99", "€60.00", "¥1,200"; rounded half up to the currency's minor units (spec 3). */
    fun money(amount: BigDecimal, currency: String): String {
        val digits = fractionDigits(currency)
        val rounded = amount.setScale(digits, RoundingMode.HALF_UP)
        val known = runCatching { Currency.getInstance(currency) }.getOrNull()
            ?: return "${plain(rounded, digits)} $currency"
        val f = NumberFormat.getCurrencyInstance(US).apply {
            this.currency = known
            minimumFractionDigits = digits
            maximumFractionDigits = digits
            roundingMode = RoundingMode.HALF_UP
        }
        // A currency without a symbol prints its code: "AFN 12" rather than "AFN12".
        return f.format(rounded).replace(CODE_THEN_DIGIT, "$1\u00A0$2")
    }

    private val CODE_THEN_DIGIT = Regex("^([A-Z]{2,3})([0-9])")

    private fun plain(amount: BigDecimal, digits: Int): String =
        NumberFormat.getNumberInstance(US).apply {
            minimumFractionDigits = digits
            maximumFractionDigits = digits
        }.format(amount)

    /** List row: "$9.99/mo", "€60.00/6 mo". */
    fun perPeriod(s: Subscription): String = "${money(s.amountValue, s.currency)}/${s.unit.shortWords(s.count)}"

    /** Detail: "$9.99 every month", "€60.00 every 6 months". */
    fun every(s: Subscription): String = "${money(s.amountValue, s.currency)} every ${s.unit.words(s.count)}"

    /** "Today", "Tomorrow", "Dec 15", "Jan 3, 2028". */
    fun dueShort(date: LocalDate, today: LocalDate): String = when (date) {
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        else -> date.format(if (date.year == today.year) SHORT_DATE else SHORT_DATE_YEAR)
    }

    /** "Tuesday, December 15, 2026". */
    fun dateLong(date: LocalDate): String = date.format(LONG_DATE)

    /** "Dec 15, 2026", for form fields. */
    fun dateMedium(date: LocalDate): String = date.format(SHORT_DATE_YEAR)

    /** "today", "tomorrow", "in 3 days", "in 5 weeks", "in 4 months". */
    fun inHowLong(date: LocalDate, today: LocalDate): String {
        val days = ChronoUnit.DAYS.between(today, date)
        return when {
            days <= 0L -> "today"
            days == 1L -> "tomorrow"
            days < 14 -> "in $days days"
            days < 60 -> "in ${days / 7} weeks"
            else -> {
                val months = ChronoUnit.MONTHS.between(today, date)
                if (months < 24) "in $months months" else "in ${ChronoUnit.YEARS.between(today, date)} years"
            }
        }
    }

    /** "1 subscription not included", "2 subscriptions not included". */
    fun excluded(n: Int): String = if (n == 1) "1 subscription not included" else "$n subscriptions not included"
}
