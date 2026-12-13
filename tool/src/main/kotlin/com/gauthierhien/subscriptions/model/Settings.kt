package com.gauthierhien.subscriptions.model

import kotlinx.serialization.Serializable

enum class SortOrder(val key: String, val label: String) {
    NEXT_DUE("nextDue", "Next payment"),
    ANNUAL_COST("annualCost", "Annual cost"),
    NAME("name", "Name");

    companion object {
        fun of(key: String): SortOrder = entries.firstOrNull { it.key == key } ?: NEXT_DUE
    }
}

/** settings.json. */
@Serializable
data class Settings(
    val version: Int = 1,
    /** Currency of the totals and of the converted amounts (USD by default, decided 2026-12-13). */
    val displayCurrency: String = DEFAULT_CURRENCY,
    val sort: String = SortOrder.NEXT_DUE.key,
) {
    val sortOrder: SortOrder get() = SortOrder.of(sort)

    companion object {
        const val DEFAULT_CURRENCY = "USD"
    }
}
