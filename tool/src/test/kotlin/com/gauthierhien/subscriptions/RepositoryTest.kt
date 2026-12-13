package com.gauthierhien.subscriptions

import com.gauthierhien.subscriptions.model.Settings
import com.gauthierhien.subscriptions.model.Subscription
import com.gauthierhien.subscriptions.store.FileIo
import com.gauthierhien.subscriptions.store.RatesCache
import com.gauthierhien.subscriptions.store.Repository
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private class MapIo(val files: MutableMap<String, String> = mutableMapOf()) : FileIo {
    override fun read(path: String) = files[path]
    override fun write(path: String, text: String) {
        files[path] = text
    }
    override fun delete(path: String) {
        files.remove(path)
    }
}

private fun s(id: String, currency: String = "EUR", created: String = "2026-12-0${id.last()}T00:00:00Z") =
    Subscription(id = id, name = id, amount = "10", currency = currency, firstBillingDate = "2026-12-20", createdAt = created)

class RepositoryTest {
    private fun cache() = RatesCache(Files.createTempDirectory("rates").toFile())

    @Test
    fun roundTripsThroughFiles() {
        val io = MapIo()
        val repo = Repository(io, cache()) { error("offline") }
        repo.upsert(s("a1"))
        repo.upsert(s("b2", "USD"))
        repo.updateSettings { it.copy(sort = "name", displayCurrency = "EUR") }
        assertTrue(io.files.getValue(Repository.LIST).contains("\"version\": 1"))

        val again = Repository(io, cache()) { error("offline") }
        assertEquals(listOf("a1", "b2"), again.subscriptions.value.map { it.id })
        assertEquals("name", again.settings.value.sort)
        assertEquals("USD", again.defaultCurrency())

        again.delete("a1")
        assertEquals(listOf("b2"), Repository(io, cache()) { error("offline") }.subscriptions.value.map { it.id })
    }

    @Test
    fun damagedFileIsSetAside() {
        val io = MapIo(mutableMapOf(Repository.LIST to "{not json", Repository.SETTINGS to "[]"))
        val repo = Repository(io, cache()) { error("offline") }
        assertTrue(repo.subscriptions.value.isEmpty())
        assertEquals(Settings(), repo.settings.value)
        assertEquals("{not json", io.files["${Repository.LIST}.bad"])
        assertFalse(io.files.containsKey(Repository.LIST))
    }

    @Test
    fun defaultsToUsd() {
        val repo = Repository(MapIo(), cache()) { error("offline") }
        assertEquals("USD", repo.settings.value.displayCurrency)
        assertEquals("USD", repo.defaultCurrency())
    }

    @Test
    fun refreshesAtMostOncePerDayAndKeepsRatesOffline() {
        var calls = 0
        val feed = "<Cube time='2026-12-14'><Cube currency='USD' rate='1.10'/></Cube>"
        val dir = cache()
        val repo = Repository(MapIo(), dir) { calls++; feed }
        val day = LocalDate.parse("2026-12-14")
        assertTrue(repo.refreshRates(day))
        assertFalse(repo.refreshRates(day))
        assertEquals(1, calls)
        assertEquals(day, repo.rates.value.date)
        assertTrue(repo.refreshRates(day, force = true))

        // Next launch, offline: the downloaded rates are still there.
        val offline = Repository(MapIo(), dir) { error("offline") }
        assertEquals(day, offline.rates.value.date)
        assertFalse(offline.refreshRates(day.plusDays(1)))
        assertEquals(day, offline.rates.value.date)
    }

    @Test
    fun failedOrGarbageDownloadKeepsSnapshot() {
        val repo = Repository(MapIo(), cache()) { "<html>maintenance</html>" }
        assertFalse(repo.refreshRates(LocalDate.parse("2026-12-14")))
        assertNotNull(repo.rates.value.currencies.firstOrNull { it == "JPY" })
        assertEquals(LocalDate.parse("2026-12-11"), repo.rates.value.date)
    }

    @Test
    fun ecbTrustBuilds() {
        assertNotNull(com.gauthierhien.subscriptions.store.EcbTrust.socketFactory)
    }
}
