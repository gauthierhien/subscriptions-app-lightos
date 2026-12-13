package com.gauthierhien.subscriptions.model

import java.math.BigDecimal
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.serialization.Serializable

/** The unit of a billing period (iOS `frequencyRaw`). */
enum class IntervalUnit(
    val key: String,
    val chrono: ChronoUnit,
    private val singular: String,
    private val plural: String,
    private val short: String,
) {
    DAY("day", ChronoUnit.DAYS, "day", "days", "day"),
    WEEK("week", ChronoUnit.WEEKS, "week", "weeks", "wk"),
    MONTH("month", ChronoUnit.MONTHS, "month", "months", "mo"),
    YEAR("year", ChronoUnit.YEARS, "year", "years", "yr");

    /** "month", "6 months". */
    fun words(count: Int): String = if (count == 1) singular else "$count $plural"

    /** "mo", "6 mo"; days read "3 days" rather than "3 day". */
    fun shortWords(count: Int): String = when {
        count == 1 -> short
        this == DAY -> "$count days"
        else -> "$count $short"
    }

    /** Label in the unit picker: "Months". */
    val title: String get() = plural.replaceFirstChar { it.uppercase() }

    companion object {
        fun of(key: String): IntervalUnit = entries.firstOrNull { it.key == key } ?: MONTH
    }
}

/**
 * One subscription, as stored in subscriptions.json (spec section 2). Amounts are decimal
 * strings, never floating point; dates are local `yyyy-MM-dd`.
 */
@Serializable
data class Subscription(
    val id: String,
    val name: String,
    val amount: String,
    val currency: String,
    val intervalUnit: String = IntervalUnit.MONTH.key,
    val intervalCount: Int = 1,
    val firstBillingDate: String,
    val notes: String? = null,
    /** ISO instant, breaks ties in the sorts. */
    val createdAt: String,
) {
    val unit: IntervalUnit get() = IntervalUnit.of(intervalUnit)

    /** Read with a minimum of 1 (iOS ADR-069). */
    val count: Int get() = intervalCount.coerceAtLeast(1)

    /** Zero when the stored text is damaged, so one bad row never breaks the totals. */
    val amountValue: BigDecimal get() = amount.toBigDecimalOrNull()?.takeIf { it.signum() > 0 } ?: BigDecimal.ZERO

    val firstDate: LocalDate get() = runCatching { LocalDate.parse(firstBillingDate) }.getOrDefault(LocalDate.EPOCH)
}
