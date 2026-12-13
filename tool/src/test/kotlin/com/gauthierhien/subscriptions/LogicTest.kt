package com.gauthierhien.subscriptions

import com.gauthierhien.subscriptions.logic.AmountEntry
import com.gauthierhien.subscriptions.logic.Currencies
import com.gauthierhien.subscriptions.logic.Draft
import com.gauthierhien.subscriptions.logic.Format
import com.gauthierhien.subscriptions.logic.Money
import com.gauthierhien.subscriptions.logic.Rates
import com.gauthierhien.subscriptions.logic.Schedule
import com.gauthierhien.subscriptions.logic.Sorting
import com.gauthierhien.subscriptions.logic.Totals
import com.gauthierhien.subscriptions.model.IntervalUnit
import com.gauthierhien.subscriptions.model.SortOrder
import com.gauthierhien.subscriptions.model.Subscription
import java.io.File
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun sub(
    name: String,
    amount: String,
    currency: String = "EUR",
    unit: IntervalUnit = IntervalUnit.MONTH,
    count: Int = 1,
    first: String = "2026-01-31",
    created: String = "2026-12-01T00:00:00Z",
) = Subscription(
    id = name,
    name = name,
    amount = amount,
    currency = currency,
    intervalUnit = unit.key,
    intervalCount = count,
    firstBillingDate = first,
    createdAt = created,
)

private fun money(v: BigDecimal, c: String) = Format.money(v, c)

class ScheduleTest {
    @Test
    fun monthlyFromJanuary31ClampsThenRecovers() {
        val s = sub("A", "10", first = "2026-01-31")
        assertEquals(LocalDate.parse("2026-02-28"), Schedule.nextDue(s, LocalDate.parse("2026-02-01")))
        assertEquals(LocalDate.parse("2026-03-31"), Schedule.nextDue(s, LocalDate.parse("2026-03-01")))
        val leap = sub("B", "10", first = "2028-01-31")
        assertEquals(LocalDate.parse("2028-02-29"), Schedule.nextDue(leap, LocalDate.parse("2028-02-10")))
    }

    @Test
    fun todayCountsAsUpcoming() {
        val s = sub("A", "10", first = "2026-01-15")
        assertEquals(LocalDate.parse("2026-12-15"), Schedule.nextDue(s, LocalDate.parse("2026-12-15")))
        assertEquals(LocalDate.parse("2027-01-15"), Schedule.nextDue(s, LocalDate.parse("2026-12-16")))
    }

    @Test
    fun futureFirstDateIsNextDue() {
        val s = sub("A", "10", first = "2027-03-01")
        assertEquals(LocalDate.parse("2027-03-01"), Schedule.nextDue(s, LocalDate.parse("2026-12-13")))
    }

    @Test
    fun everyTwoWeeksAndEveryThreeDays() {
        val w = sub("W", "5", unit = IntervalUnit.WEEK, count = 2, first = "2026-12-01")
        assertEquals(LocalDate.parse("2026-12-15"), Schedule.nextDue(w, LocalDate.parse("2026-12-13")))
        val d = sub("D", "1", unit = IntervalUnit.DAY, count = 3, first = "2026-12-01")
        assertEquals(LocalDate.parse("2026-12-13"), Schedule.nextDue(d, LocalDate.parse("2026-12-13")))
        assertEquals(LocalDate.parse("2026-12-16"), Schedule.nextDue(d, LocalDate.parse("2026-12-14")))
    }

    @Test
    fun yearlyOnFebruary29() {
        val s = sub("Y", "10", unit = IntervalUnit.YEAR, first = "2024-02-29")
        assertEquals(LocalDate.parse("2027-02-28"), Schedule.nextDue(s, LocalDate.parse("2026-12-13")))
        assertEquals(LocalDate.parse("2028-02-29"), Schedule.nextDue(s, LocalDate.parse("2027-03-01")))
    }

    @Test
    fun countBelowOneReadsAsOne() {
        val s = sub("A", "10", count = 0, first = "2026-11-20")
        assertEquals(LocalDate.parse("2026-12-20"), Schedule.nextDue(s, LocalDate.parse("2026-12-13")))
    }
}

class MoneyTest {
    @Test
    fun sixtyEuroEverySixMonths() {
        val s = sub("A", "60", count = 6)
        assertEquals("€10.00", money(Money.monthly(s), "EUR"))
        assertEquals("€120.00", money(Money.annual(s), "EUR"))
    }

    @Test
    fun weeklyAndYearlySmoothing() {
        val w = sub("W", "7", unit = IntervalUnit.WEEK)
        assertEquals("€365.25", money(Money.annual(w), "EUR"))
        val y = sub("Y", "120", unit = IntervalUnit.YEAR)
        assertEquals("€10.00", money(Money.monthly(y), "EUR"))
    }

    @Test
    fun totalsExcludeCurrenciesWithoutRate() {
        val rates = Rates.snapshot
        val items = listOf(sub("A", "10", "EUR"), sub("B", "500", "ARS"), sub("C", "10", "USD"))
        val t = Totals.of(items, "EUR", rates)
        assertEquals(1, t.excluded)
        // 120 EUR + 120 USD / 1.0820
        assertEquals("€230.91", money(t.annual, "EUR"))
        assertEquals("1 subscription not included", Format.excluded(t.excluded))
        assertEquals("2 subscriptions not included", Format.excluded(2))
    }

    @Test
    fun crossRatesGoThroughEuro() {
        val r = Rates.snapshot
        val v = assertNotNull(r.convert(BigDecimal("108.20"), "USD", "GBP"))
        assertEquals("£83.51", money(v, "GBP"))
        assertNull(r.convert(BigDecimal.ONE, "ARS", "EUR"))
        assertNull(r.convert(BigDecimal.ONE, "EUR", "ARS"))
        assertEquals(BigDecimal.ONE, r.convert(BigDecimal.ONE, "ARS", "ARS"))
    }
}

class RatesTest {
    @Test
    fun parsesEcbFeed() {
        val xml = """<Cube><Cube time='2026-12-12'><Cube currency='USD' rate='1.09'/><Cube currency="JPY" rate="170"/></Cube></Cube>"""
        val r = assertNotNull(Rates.parse(xml))
        assertEquals(LocalDate.parse("2026-12-12"), r.date)
        assertEquals(listOf("EUR", "JPY", "USD"), r.currencies)
    }

    @Test
    fun rejectsGarbage() {
        assertNull(Rates.parse("<html>Service unavailable</html>"))
        assertNull(Rates.parse("<Cube time='2026-12-12'></Cube>"))
    }

    @Test
    fun snapshotHasTheEcbCurrencies() {
        assertEquals(30, Rates.snapshot.currencies.size)
        assertEquals(LocalDate.parse("2026-12-11"), Rates.snapshot.date)
    }
}

class SortingTest {
    private val today = LocalDate.parse("2026-12-13")
    private val items = listOf(
        sub("netflix", "15", "USD", first = "2026-12-20", created = "2026-12-01T00:00:00Z"),
        sub("Gym", "40", "EUR", first = "2026-12-14", created = "2026-12-02T00:00:00Z"),
        sub("Bank", "1000", "ARS", first = "2026-12-13", created = "2026-12-03T00:00:00Z"),
        sub("apple", "100", "EUR", unit = IntervalUnit.YEAR, first = "2027-06-01", created = "2026-12-04T00:00:00Z"),
    )

    private fun names(order: SortOrder) = Sorting.sort(items, order, today, "USD", Rates.snapshot).map { it.name }

    @Test
    fun byNextDue() = assertEquals(listOf("Bank", "Gym", "netflix", "apple"), names(SortOrder.NEXT_DUE))

    @Test
    fun byNameIgnoresCase() = assertEquals(listOf("apple", "Bank", "Gym", "netflix"), names(SortOrder.NAME))

    @Test
    fun byAnnualCostWithUnconvertibleLast() = assertEquals(listOf("Gym", "netflix", "apple", "Bank"), names(SortOrder.ANNUAL_COST))
}

class NaturalOrderTest {
    @Test
    fun accentsCaseAndNumbers() {
        val names = listOf("Plan 10", "éclair", "plan 2", "Zoo", "Eclair B", "apple")
        assertEquals(listOf("apple", "éclair", "Eclair B", "plan 2", "Plan 10", "Zoo"), names.sortedWith(com.gauthierhien.subscriptions.logic.NaturalOrder))
    }
}

class FormatTest {
    private val today = LocalDate.parse("2026-12-13")

    @Test
    fun rowsAndDetail() {
        assertEquals("$9.99/mo", Format.perPeriod(sub("A", "9.99", "USD")))
        assertEquals("€60.00/6 mo", Format.perPeriod(sub("A", "60", count = 6)))
        assertEquals("£89.00/yr", Format.perPeriod(sub("A", "89", "GBP", unit = IntervalUnit.YEAR)))
        assertEquals("€1.00/3 days", Format.perPeriod(sub("A", "1", unit = IntervalUnit.DAY, count = 3)))
        assertEquals("€60.00 every 6 months", Format.every(sub("A", "60", count = 6)))
        assertEquals("$9.99 every month", Format.every(sub("A", "9.99", "USD")))
    }

    @Test
    fun yenHasNoDecimalsAndRoundsHalfUp() {
        assertEquals("¥1,200", Format.money(BigDecimal("1199.5"), "JPY"))
        assertEquals("$0.13", Format.money(BigDecimal("0.125"), "USD"))
    }

    @Test
    fun dueDates() {
        assertEquals("Today", Format.dueShort(today, today))
        assertEquals("Tomorrow", Format.dueShort(today.plusDays(1), today))
        assertEquals("Dec 20", Format.dueShort(LocalDate.parse("2026-12-20"), today))
        assertEquals("Jan 3, 2027", Format.dueShort(LocalDate.parse("2027-01-03"), today))
        assertEquals("Sunday, December 20, 2026", Format.dateLong(LocalDate.parse("2026-12-20")))
        assertEquals("in 7 days", Format.inHowLong(LocalDate.parse("2026-12-20"), today))
        assertEquals("in 3 weeks", Format.inHowLong(LocalDate.parse("2027-01-03"), today))
        assertEquals("in 6 months", Format.inHowLong(LocalDate.parse("2027-06-13"), today))
    }
}

class DraftTest {
    private val today = LocalDate.parse("2026-12-13")

    @Test
    fun cannotSaveWithoutNameOrAmount() {
        val blank = Draft.blank("USD", today)
        assertFalse(blank.canSave)
        assertFalse(blank.copy(name = "A").canSave)
        assertFalse(blank.copy(name = "  ", amount = "5").canSave)
        assertFalse(blank.copy(name = "A", amount = "0").canSave)
        assertTrue(blank.copy(name = "A", amount = "5").canSave)
    }

    @Test
    fun savingStoresNextPaymentAsFirstDate() {
        val d = Draft.blank("USD", today).copy(name = " Netflix ", amount = "15.490", nextPayment = LocalDate.parse("2026-12-20"), notes = "  ")
        val s = assertNotNull(d.toSubscription(Instant.parse("2026-12-13T10:00:00Z")) { "id1" })
        assertEquals("Netflix", s.name)
        assertEquals("15.49", s.amount)
        assertEquals("2026-12-20", s.firstBillingDate)
        assertNull(s.notes)
        assertEquals("2026-12-13T10:00:00Z", s.createdAt)
    }

    @Test
    fun editingKeepsIdAndCreationAndShowsNextDue() {
        val s = sub("A", "10", first = "2026-01-31")
        val d = Draft.of(s, today)
        assertEquals(LocalDate.parse("2026-12-31"), d.nextPayment)
        val saved = assertNotNull(d.copy(amount = "12").toSubscription(Instant.now()))
        assertEquals(s.id, saved.id)
        assertEquals(s.createdAt, saved.createdAt)
        assertEquals("2026-12-31", saved.firstBillingDate)
    }

    @Test
    fun amountKeypad() {
        var e = AmountEntry(fractionDigits = 2)
        "9.999".forEach { e = e.type(it) }
        assertEquals("9.99", e.text)
        e = AmountEntry(fractionDigits = 2).type('.').type('5')
        assertEquals("0.5", e.text)
        e = AmountEntry(fractionDigits = 0).type('1').type('.').type('2')
        assertEquals("12", e.text)
        e = AmountEntry().type('0').type('0').type('7')
        assertEquals("07".trimStart('0'), e.text)
        assertNull(AmountEntry().type('0').value)
        assertEquals("1", AmountEntry("12").erase().text)
    }
}

class CurrenciesTest {
    @Test
    fun ecbFirstThenOthers() {
        val all = Currencies.all(Rates.snapshot)
        assertEquals("AUD", all.first().code)
        assertEquals("Afghan Afghani", all[30].name)
        assertTrue(all.take(30).all { it.hasRate })
        assertTrue(all.any { it.code == "ARS" && !it.hasRate })
        assertFalse(all.any { it.code == "XAU" })
        assertEquals("US Dollar", Currencies.name("USD"))
    }
}

class VersionTest {
    @Test
    fun aboutMatchesLighttool() {
        val toml = File("lighttool.toml").readText()
        assertTrue(toml.contains("versionName = \"${SubscriptionsEntryPoint.VERSION}\""))
    }
}
