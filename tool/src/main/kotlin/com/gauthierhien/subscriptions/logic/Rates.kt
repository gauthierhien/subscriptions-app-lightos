package com.gauthierhien.subscriptions.logic

import java.math.BigDecimal
import java.math.MathContext
import java.time.LocalDate

/**
 * ECB reference rates: units of each currency for one euro (spec 4, iOS ADR-011). Cross rates
 * go through the euro. A currency the ECB does not publish has no rate, and nothing is
 * converted from or to it.
 */
data class Rates(val date: LocalDate, private val perEuro: Map<String, BigDecimal>) {

    fun has(currency: String): Boolean = currency == EUR || perEuro.containsKey(currency)

    /** Currencies with a rate, EUR first, then by code. */
    val currencies: List<String> get() = listOf(EUR) + perEuro.keys.filter { it != EUR }.sorted()

    /** [amount] in [from], expressed in [to]; null when either has no rate. Unrounded. */
    fun convert(amount: BigDecimal, from: String, to: String): BigDecimal? {
        if (from == to) return amount
        val fromRate = rate(from) ?: return null
        val toRate = rate(to) ?: return null
        return amount.divide(fromRate, MC).multiply(toRate, MC)
    }

    private fun rate(currency: String): BigDecimal? = if (currency == EUR) BigDecimal.ONE else perEuro[currency]

    companion object {
        const val EUR = "EUR"
        const val URL = "https://www.ecb.europa.eu/stats/eurofxref/eurofxref-daily.xml"
        private val MC = MathContext.DECIMAL128

        private val TIME = Regex("""time=['"](\d{4}-\d{2}-\d{2})['"]""")
        private val RATE = Regex("""currency=['"]([A-Z]{3})['"]\s+rate=['"]([0-9]+(?:\.[0-9]+)?)['"]""")

        /** Parses eurofxref-daily.xml; null when it holds no date or no rate. */
        fun parse(xml: String): Rates? {
            val date = TIME.find(xml)?.groupValues?.get(1)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
            val rates = RATE.findAll(xml)
                .mapNotNull { m -> m.groupValues[2].toBigDecimalOrNull()?.takeIf { it.signum() > 0 }?.let { m.groupValues[1] to it } }
                .toMap()
            if (rates.isEmpty()) return null
            return Rates(date, rates)
        }

        /** Shipped in the APK so the tool converts offline from the first launch. */
        val snapshot: Rates by lazy { requireNotNull(parse(SNAPSHOT_XML)) }
    }
}

/** eurofxref-daily.xml of 2026-12-11, trimmed to the rates. */
private const val SNAPSHOT_XML = """
<Cube time='2026-12-11'>
<Cube currency='USD' rate='1.0820'/>
<Cube currency='JPY' rate='174.42'/>
<Cube currency='CZK' rate='24.495'/>
<Cube currency='DKK' rate='7.4751'/>
<Cube currency='GBP' rate='0.83505'/>
<Cube currency='HUF' rate='368.43'/>
<Cube currency='PLN' rate='4.4675'/>
<Cube currency='RON' rate='5.3491'/>
<Cube currency='SEK' rate='11.2785'/>
<Cube currency='CHF' rate='0.9297'/>
<Cube currency='ISK' rate='136.80'/>
<Cube currency='NOK' rate='10.7260'/>
<Cube currency='TRY' rate='55.4064'/>
<Cube currency='AUD' rate='1.6561'/>
<Cube currency='BRL' rate='6.2078'/>
<Cube currency='CAD' rate='1.5524'/>
<Cube currency='CNY' rate='7.2284'/>
<Cube currency='HKD' rate='8.4751'/>
<Cube currency='IDR' rate='19898.95'/>
<Cube currency='ILS' rate='3.5935'/>
<Cube currency='INR' rate='100.0040'/>
<Cube currency='KRW' rate='1434.19'/>
<Cube currency='MXN' rate='21.5423'/>
<Cube currency='MYR' rate='4.5152'/>
<Cube currency='NZD' rate='2.0065'/>
<Cube currency='PHP' rate='69.292'/>
<Cube currency='SGD' rate='1.4024'/>
<Cube currency='THB' rate='36.745'/>
<Cube currency='ZAR' rate='18.9058'/>
</Cube>
"""
