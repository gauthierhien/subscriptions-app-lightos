package com.gauthierhien.subscriptions

import com.gauthierhien.subscriptions.store.FileIo
import com.gauthierhien.subscriptions.store.RatesCache
import com.gauthierhien.subscriptions.store.Repository
import com.thelightphone.sdk.EntryPoint
import com.thelightphone.sdk.LightEntryPoint
import com.thelightphone.sdk.LightFileShare
import com.thelightphone.toolmanager.ClientLeafNode
import com.thelightphone.toolmanager.ClientToolManifest
import com.thelightphone.toolmanager.FileBrowserSpec
import java.io.File

@EntryPoint
object SubscriptionsEntryPoint : LightEntryPoint {
    /** Folder under files/shared that holds the tool's data (one segment: the Tool Manager rejects slashes). */
    const val DATA_DIR = Repository.DIR

    /** Shown in Settings; kept equal to lighttool.toml's versionName by a test. */
    const val VERSION = "1.0.0"

    const val SOURCE_URL = "github.com/gauthierhien/subscriptions-app-lightos"

    override fun getToolManagerManifest(): ClientToolManifest =
        ClientToolManifest(
            title = "Subscriptions",
            roots = listOf(
                ClientLeafNode(
                    FileBrowserSpec(
                        label = "Subscriptions",
                        path = DATA_DIR,
                        headerText = "Your subscriptions and settings. Nothing leaves the phone except through these backups.",
                    ),
                    canBeBackedUp = true,
                ),
            ),
        )

    override suspend fun onToolManagerDataUpdate() {
        SubscriptionsApp.current()?.repo?.reload()
    }
}

/** LightFileShare writes through a temporary file and an atomic rename. */
private class FileShareIo(private val share: LightFileShare) : FileIo {
    override fun read(path: String): String? = share.read(path) { it.readText() }
    override fun write(path: String, text: String) = share.writeBytes(path, text.toByteArray(Charsets.UTF_8))
    override fun delete(path: String) {
        share.delete(path)
    }
}

/** The one repository of the tool, shared by every screen. */
class SubscriptionsApp private constructor(share: LightFileShare, filesDir: File) {
    val repo = Repository(FileShareIo(share), RatesCache(File(filesDir, "rates")))

    companion object {
        @Volatile private var instance: SubscriptionsApp? = null

        fun current(): SubscriptionsApp? = instance

        fun get(share: LightFileShare, filesDir: File): SubscriptionsApp =
            instance ?: synchronized(this) { instance ?: SubscriptionsApp(share, filesDir).also { instance = it } }
    }
}
