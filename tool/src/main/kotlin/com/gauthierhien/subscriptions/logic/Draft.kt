package com.gauthierhien.subscriptions.logic

import com.gauthierhien.subscriptions.model.IntervalUnit
import com.gauthierhien.subscriptions.model.Subscription
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/**
 * The add/edit form (spec 5.3). The form asks for the next payment; saving stores it as the
 * first billing date (spec 3), since v1 has no use for the history before it.
 */
data class Draft(
    val original: Subscription?,
    val name: String,
    /** As typed on the keypad, e.g. "9.9". */
    val amount: String,
    val currency: String,
    val unit: IntervalUnit,
    val count: Int,
    val nextPayment: LocalDate,
    val notes: String,
) {
    val isNew: Boolean get() = original == null

    val amountValue: BigDecimal? get() = amount.toBigDecimalOrNull()?.takeIf { it.signum() > 0 }

    val canSave: Boolean get() = name.isNotBlank() && amountValue != null

    fun toSubscription(now: Instant, newId: () -> String = { UUID.randomUUID().toString() }): Subscription? {
        val value = amountValue ?: return null
        if (name.isBlank()) return null
        return Subscription(
            id = original?.id ?: newId(),
            name = name.trim(),
            amount = value.stripTrailingZeros().toPlainString(),
            currency = currency,
            intervalUnit = unit.key,
            intervalCount = count.coerceAtLeast(1),
            firstBillingDate = nextPayment.toString(),
            notes = notes.trim().ifEmpty { null },
            createdAt = original?.createdAt ?: now.toString(),
        )
    }

    companion object {
        fun of(s: Subscription, today: LocalDate) = Draft(
            original = s,
            name = s.name,
            amount = s.amountValue.stripTrailingZeros().toPlainString(),
            currency = s.currency,
            unit = s.unit,
            count = s.count,
            nextPayment = Schedule.nextDue(s, today),
            notes = s.notes.orEmpty(),
        )

        /** New subscription: monthly, due today, in [currency]. */
        fun blank(currency: String, today: LocalDate) = Draft(
            original = null,
            name = "",
            amount = "",
            currency = currency,
            unit = IntervalUnit.MONTH,
            count = 1,
            nextPayment = today,
            notes = "",
        )
    }
}

/**
 * Digits typed on the amount keypad: at most one decimal point, no more decimals than the
 * currency has, at most 9 digits before the point.
 */
data class AmountEntry(val text: String = "", val fractionDigits: Int = 2) {
    fun type(key: Char): AmountEntry {
        val point = text.indexOf('.')
        return when {
            key == '.' -> when {
                fractionDigits == 0 || point >= 0 -> this
                text.isEmpty() -> copy(text = "0.")
                else -> copy(text = "$text.")
            }
            !key.isDigit() -> this
            point >= 0 && text.length - point - 1 >= fractionDigits -> this
            point < 0 && text.length >= 9 -> this
            text == "0" -> copy(text = key.toString())
            else -> copy(text = text + key)
        }
    }

    fun erase() = copy(text = text.dropLast(1))

    val value: BigDecimal? get() = text.toBigDecimalOrNull()?.takeIf { it.signum() > 0 }
}
