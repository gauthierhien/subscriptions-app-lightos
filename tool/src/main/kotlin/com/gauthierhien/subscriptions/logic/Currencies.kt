package com.gauthierhien.subscriptions.logic

import java.util.Currency
import java.util.Locale

/** The currency picker: ECB currencies first, then every other current ISO 4217 currency. */
object Currencies {
    data class Entry(val code: String, val name: String, val hasRate: Boolean)

    fun name(code: String): String =
        runCatching { Currency.getInstance(code).getDisplayName(Locale.US) }.getOrNull()?.takeIf { it != code } ?: code

    /** "US Dollar (USD)". */
    fun label(code: String): String = name(code).let { if (it == code) code else "$it ($code)" }

    /** Both groups sorted by name, as the picker shows names. */
    fun all(rates: Rates): List<Entry> {
        val withRate = rates.currencies.toSet()
        val byName = compareBy<Entry, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
        val ecb = withRate.map { Entry(it, name(it), true) }.sortedWith(byName)
        val others = ISO_4217.split(' ')
            .filter { it !in withRate }
            .map { Entry(it, name(it), false) }
            // A code the system can't name is left out rather than shown bare.
            .filter { it.name != it.code }
            .sortedWith(byName)
        return ecb + others
    }

    /**
     * Currencies in circulation (ISO 4217 list one, 2025), without funds, metals and test codes:
     * the system list also carries withdrawn ones such as the Austrian schilling.
     */
    private const val ISO_4217 =
        "AED AFN ALL AMD AOA ARS AUD AWG AZN BAM BBD BDT BHD BIF BMD BND BOB BRL BSD BTN BWP BYN BZD " +
            "CAD CDF CHF CLP CNY COP CRC CUP CVE CZK DJF DKK DOP DZD EGP ERN ETB EUR FJD FKP GBP GEL GHS " +
            "GIP GMD GNF GTQ GYD HKD HNL HTG HUF IDR ILS INR IQD IRR ISK JMD JOD JPY KES KGS KHR KMF KPW " +
            "KRW KWD KYD KZT LAK LBP LKR LRD LSL LYD MAD MDL MGA MKD MMK MNT MOP MRU MUR MVR MWK MXN MYR " +
            "MZN NAD NGN NIO NOK NPR NZD OMR PAB PEN PGK PHP PKR PLN PYG QAR RON RSD RUB RWF SAR SBD SCR " +
            "SDG SEK SGD SHP SLE SOS SRD SSP STN SVC SYP SZL THB TJS TMT TND TOP TRY TTD TWD TZS UAH UGX " +
            "USD UYU UZS VES VND VUV WST XAF XCD XOF XPF YER ZAR ZMW"
}
