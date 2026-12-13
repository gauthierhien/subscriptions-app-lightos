package com.gauthierhien.subscriptions.store

import com.gauthierhien.subscriptions.logic.Rates
import com.gauthierhien.subscriptions.model.Settings
import com.gauthierhien.subscriptions.model.Subscription
import java.io.File
import java.net.URL
import java.security.KeyStore
import java.security.cert.CertificateFactory
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The few file operations the repository needs; LightFileShare on the phone, a map in tests. */
interface FileIo {
    fun read(path: String): String?
    /** Replaces the file atomically (temporary file, then rename). */
    fun write(path: String, text: String)
    fun delete(path: String)
}

/** Downloads eurofxref-daily.xml; throws on any failure. */
fun interface RatesFetcher {
    fun fetch(): String

    companion object {
        /** One GET to the ECB, with no cookie and nothing about the user. */
        val ECB = RatesFetcher {
            try {
                get(null)
            } catch (e: SSLHandshakeException) {
                // The ECB certificate chains to a root newer than Android 14's store: retry
                // trusting that one root too (see EcbTrust).
                get(EcbTrust.socketFactory)
            }
        }

        private fun get(factory: SSLSocketFactory?): String {
            val connection = URL(Rates.URL).openConnection() as HttpsURLConnection
            try {
                if (factory != null) connection.sslSocketFactory = factory
                connection.connectTimeout = 10_000
                connection.readTimeout = 10_000
                connection.useCaches = false
                check(connection.responseCode == 200) { "HTTP ${connection.responseCode}" }
                return connection.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
            } finally {
                connection.disconnect()
            }
        }
    }
}

/**
 * www.ecb.europa.eu presents a Sectigo chain whose root, "Sectigo Public Server Authentication
 * Root E46" (2021), is missing from the Android 14 certificate store (checked on the LP3
 * emulator, 2026-12-13). This trusts the system roots plus that one root, copied from the
 * macOS root store (SHA-256 C9:0F:26:F0:FB:1B:40:18:B2:22:27:51:9B:5C:A2:B5:3E:2C:A5:B3:BE:5C:
 * F1:8E:FE:1B:EF:47:38:0C:53:83, valid until 2046), and is only used for the ECB request.
 */
internal object EcbTrust {
    private const val SECTIGO_E46 = """
-----BEGIN CERTIFICATE-----
MIICOjCCAcGgAwIBAgIQQvLM2htpN0RfFf51KBC49DAKBggqhkjOPQQDAzBfMQsw
CQYDVQQGEwJHQjEYMBYGA1UEChMPU2VjdGlnbyBMaW1pdGVkMTYwNAYDVQQDEy1T
ZWN0aWdvIFB1YmxpYyBTZXJ2ZXIgQXV0aGVudGljYXRpb24gUm9vdCBFNDYwHhcN
MjEwMzIyMDAwMDAwWhcNNDYwMzIxMjM1OTU5WjBfMQswCQYDVQQGEwJHQjEYMBYG
A1UEChMPU2VjdGlnbyBMaW1pdGVkMTYwNAYDVQQDEy1TZWN0aWdvIFB1YmxpYyBT
ZXJ2ZXIgQXV0aGVudGljYXRpb24gUm9vdCBFNDYwdjAQBgcqhkjOPQIBBgUrgQQA
IgNiAAR2+pmpbiDt+dd34wc7qNs9Xzjoq1WmVk/WSOrsfy2qw7LFeeyZYX8QeccC
WvkEN/U0NSt3zn8gj1KjAIns1aeibVvjS5KToID1AZTc8GgHHs3u/iVStSBDHBv+
6xnOQ6OjQjBAMB0GA1UdDgQWBBTRItpMWfFLXyY4qp3W7usNw/upYTAOBgNVHQ8B
Af8EBAMCAYYwDwYDVR0TAQH/BAUwAwEB/zAKBggqhkjOPQQDAwNnADBkAjAn7qRa
qCG76UeXlImldCBteU/IvZNeWBj7LRoAasm4PdCkT0RHlAFWovgzJQxC36oCMB3q
4S6ILuH5px0CMk7yn2xVdOOurvulGu7t0vzCAxHrRVxgED1cf5kDW21USAGKcw==
-----END CERTIFICATE-----
"""

    val socketFactory: SSLSocketFactory by lazy {
        val store = KeyStore.getInstance(KeyStore.getDefaultType()).apply { load(null, null) }
        // System roots first, so a later change of CA at the ECB keeps working.
        val system = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()).apply { init(null as KeyStore?) }
        system.trustManagers.filterIsInstance<X509TrustManager>().flatMap { it.acceptedIssuers.toList() }
            .forEachIndexed { i, cert -> store.setCertificateEntry("system$i", cert) }
        val e46 = CertificateFactory.getInstance("X.509").generateCertificate(SECTIGO_E46.trimIndent().byteInputStream())
        store.setCertificateEntry("sectigo-e46", e46)
        val tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()).apply { init(store) }
        SSLContext.getInstance("TLS").apply { init(null, tmf.trustManagers, null) }.socketFactory
    }
}

/**
 * The last rates downloaded, and the day they were last asked for, kept in the tool's private
 * files: a cache, not user data, so it stays out of the Tool Manager folder and its backups.
 */
class RatesCache(private val dir: File) {
    private val xml get() = File(dir, "ecb-rates.xml")
    private val checked get() = File(dir, "ecb-checked.txt")

    fun load(): Rates? = runCatching { Rates.parse(xml.readText()) }.getOrNull()

    fun save(text: String) {
        dir.mkdirs()
        val tmp = File(dir, "ecb-rates.xml.tmp")
        tmp.writeText(text)
        tmp.renameTo(xml)
    }

    fun lastChecked(): LocalDate? = runCatching { LocalDate.parse(checked.readText().trim()) }.getOrNull()

    fun markChecked(day: LocalDate) {
        dir.mkdirs()
        checked.writeText(day.toString())
    }
}

/**
 * subscriptions.json and settings.json under `files/shared/subscriptions/`, visible and backed
 * up by the Tool Manager. A file that can't be read is renamed `.bad` and the tool starts from
 * an empty list (or default settings), like Babylog.
 */
class Repository(
    private val io: FileIo,
    private val cache: RatesCache,
    private val fetcher: RatesFetcher = RatesFetcher.ECB,
) {
    @Serializable
    private data class ListFile(val version: Int = 1, val subscriptions: List<Subscription> = emptyList())

    private val _subscriptions = MutableStateFlow(loadList())
    val subscriptions: StateFlow<List<Subscription>> = _subscriptions.asStateFlow()

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    private val _rates = MutableStateFlow(newest(cache.load(), Rates.snapshot))
    val rates: StateFlow<Rates> = _rates.asStateFlow()

    fun find(id: String): Subscription? = _subscriptions.value.firstOrNull { it.id == id }

    /** Currency for a new subscription: that of the last one added, else the display currency. */
    fun defaultCurrency(): String =
        _subscriptions.value.maxByOrNull { it.createdAt }?.currency ?: _settings.value.displayCurrency

    @Synchronized
    fun upsert(s: Subscription) {
        writeList(_subscriptions.value.filterNot { it.id == s.id } + s)
    }

    @Synchronized
    fun delete(id: String) {
        writeList(_subscriptions.value.filterNot { it.id == id })
    }

    @Synchronized
    fun updateSettings(transform: (Settings) -> Settings) {
        val next = transform(_settings.value)
        io.write(SETTINGS, json.encodeToString(Settings.serializer(), next))
        _settings.value = next
    }

    /** Rereads both files, e.g. after the Tool Manager restored a backup. */
    @Synchronized
    fun reload() {
        _subscriptions.value = loadList()
        _settings.value = loadSettings()
    }

    /**
     * Downloads the ECB rates at most once per calendar day ([force] skips that check). Fails
     * silently and keeps the last rates. Blocking: call it off the main thread.
     */
    fun refreshRates(today: LocalDate, force: Boolean = false): Boolean {
        if (!force && cache.lastChecked() == today) return false
        val text = runCatching { fetcher.fetch() }.onFailure { System.err.println("ECB rates: $it") }.getOrNull() ?: return false
        val parsed = Rates.parse(text) ?: return false
        cache.save(text)
        cache.markChecked(today)
        _rates.value = newest(parsed, _rates.value)
        return true
    }

    private fun newest(a: Rates?, b: Rates): Rates = if (a != null && !a.date.isBefore(b.date)) a else b

    private fun writeList(items: List<Subscription>) {
        val sorted = items.sortedBy { it.createdAt }
        io.write(LIST, json.encodeToString(ListFile.serializer(), ListFile(subscriptions = sorted)))
        _subscriptions.value = sorted
    }

    private fun loadList(): List<Subscription> {
        val text = io.read(LIST) ?: return emptyList()
        return runCatching { json.decodeFromString(ListFile.serializer(), text).subscriptions }.getOrElse {
            // Keep the bytes for a human to look at, and start afresh.
            io.write("$LIST.bad", text)
            io.delete(LIST)
            emptyList()
        }
    }

    private fun loadSettings(): Settings {
        val text = io.read(SETTINGS) ?: return Settings()
        return runCatching { json.decodeFromString(Settings.serializer(), text) }.getOrElse {
            io.write("$SETTINGS.bad", text)
            io.delete(SETTINGS)
            Settings()
        }
    }

    companion object {
        const val DIR = "subscriptions"
        const val LIST = "$DIR/subscriptions.json"
        const val SETTINGS = "$DIR/settings.json"

        val json = Json {
            ignoreUnknownKeys = true
            prettyPrint = true
            explicitNulls = false
            encodeDefaults = true
        }
    }
}
