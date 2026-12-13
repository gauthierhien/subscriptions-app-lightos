package com.gauthierhien.subscriptions.logic

import com.gauthierhien.subscriptions.model.IntervalUnit
import com.gauthierhien.subscriptions.model.SortOrder
import com.gauthierhien.subscriptions.model.Subscription
import java.math.BigDecimal
import java.math.MathContext
import java.time.LocalDate

/** Smoothing (iOS ADR-014): unrounded BigDecimal, rounded only when displayed. */
object Money {
    private val MC = MathContext.DECIMAL128
    private val DAYS_PER_YEAR = BigDecimal("365.25")
    private val TWELVE = BigDecimal(12)

    /** Billing periods in a year: 365.25 / days per period. */
    fun periodsPerYear(unit: IntervalUnit, count: Int): BigDecimal {
        val perYear = when (unit) {
            IntervalUnit.DAY -> DAYS_PER_YEAR
            IntervalUnit.WEEK -> DAYS_PER_YEAR.divide(BigDecimal(7), MC)
            IntervalUnit.MONTH -> TWELVE
            IntervalUnit.YEAR -> BigDecimal.ONE
        }
        return perYear.divide(BigDecimal(count.coerceAtLeast(1)), MC)
    }

    /** In the subscription's own currency. */
    fun annual(s: Subscription): BigDecimal = s.amountValue.multiply(periodsPerYear(s.unit, s.count), MC)

    fun monthly(s: Subscription): BigDecimal = annual(s).divide(TWELVE, MC)

    /** In [currency]; null when there is no rate for one of the two currencies. */
    fun annualIn(s: Subscription, currency: String, rates: Rates): BigDecimal? = rates.convert(annual(s), s.currency, currency)

    fun monthlyIn(s: Subscription, currency: String, rates: Rates): BigDecimal? = rates.convert(monthly(s), s.currency, currency)
}

data class Totals(val annual: BigDecimal, val monthly: BigDecimal, val excluded: Int) {
    companion object {
        /**
         * Sums the subscriptions that convert to [currency]; the others are counted in
         * [Totals.excluded] (spec 4: never an invented rate, never a wrong total).
         */
        fun of(items: List<Subscription>, currency: String, rates: Rates): Totals {
            var annual = BigDecimal.ZERO
            var excluded = 0
            for (s in items) {
                val a = Money.annualIn(s, currency, rates)
                if (a == null) excluded++ else annual = annual.add(a)
            }
            return Totals(annual, annual.divide(BigDecimal(12), MathContext.DECIMAL128), excluded)
        }
    }
}

object Sorting {
    fun sort(items: List<Subscription>, order: SortOrder, today: LocalDate, currency: String, rates: Rates): List<Subscription> {
        val byName = compareBy<Subscription, String>(NaturalOrder) { it.name }.thenBy { it.createdAt }
        return when (order) {
            SortOrder.NEXT_DUE -> items.sortedWith(compareBy<Subscription> { Schedule.nextDue(it, today) }.then(byName))
            SortOrder.NAME -> items.sortedWith(byName)
            SortOrder.ANNUAL_COST -> {
                // Most expensive first; what cannot be converted goes last, by name.
                val (known, unknown) = items.partition { Money.annualIn(it, currency, rates) != null }
                known.sortedWith(compareByDescending<Subscription> { Money.annualIn(it, currency, rates) }.then(byName)) +
                    unknown.sortedWith(byName)
            }
        }
    }
}

/**
 * Name order: ignores case and accents ("éclair" next to "Eclair"), and reads runs of digits as
 * numbers ("Plan 2" before "Plan 10").
 */
object NaturalOrder : Comparator<String> {
    private val collator = java.text.Collator.getInstance(java.util.Locale.US).apply { strength = java.text.Collator.PRIMARY }
    private val CHUNK = Regex("""\d+|\D+""")

    override fun compare(a: String, b: String): Int {
        val x = CHUNK.findAll(a.trim()).map { it.value }.toList()
        val y = CHUNK.findAll(b.trim()).map { it.value }.toList()
        for (i in 0 until minOf(x.size, y.size)) {
            val p = x[i]
            val q = y[i]
            val c = if (p[0].isDigit() && q[0].isDigit()) p.toBigInteger().compareTo(q.toBigInteger()).takeIf { it != 0 } ?: p.length.compareTo(q.length)
            else collator.compare(p, q)
            if (c != 0) return c
        }
        return x.size.compareTo(y.size)
    }
}
