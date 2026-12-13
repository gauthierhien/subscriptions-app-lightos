package com.gauthierhien.subscriptions.logic

import com.gauthierhien.subscriptions.model.Subscription
import java.time.LocalDate

/** Billing dates (spec 3, iOS ADR-035). */
object Schedule {
    /**
     * Occurrence [n], computed from the first date in one addition, never by chaining, so a
     * monthly subscription of January 31 falls on February 28 (or 29), then March 31.
     */
    fun occurrence(s: Subscription, n: Long): LocalDate = s.firstDate.plus(n * s.count, s.unit.chrono)

    /** The first occurrence on or after [today]: a payment due today is still upcoming. */
    fun nextDue(s: Subscription, today: LocalDate): LocalDate {
        if (!s.firstDate.isBefore(today)) return s.firstDate
        // Estimate from the number of whole units elapsed, then settle on the exact one.
        var n = (s.unit.chrono.between(s.firstDate, today) / s.count).coerceAtLeast(0)
        while (n > 0 && !occurrence(s, n - 1).isBefore(today)) n--
        while (occurrence(s, n).isBefore(today)) n++
        return occurrence(s, n)
    }
}
