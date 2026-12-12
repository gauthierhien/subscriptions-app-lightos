package com.gauthierhien.subscriptions

import com.thelightphone.sdk.EntryPoint
import com.thelightphone.sdk.LightEntryPoint
import com.thelightphone.toolmanager.ClientLeafNode
import com.thelightphone.toolmanager.ClientToolManifest
import com.thelightphone.toolmanager.FileBrowserSpec

@EntryPoint
object SubscriptionsEntryPoint : LightEntryPoint {
    /** Folder under files/shared that holds the tool's data (one segment: the Tool Manager rejects slashes). */
    const val DATA_DIR = "subscriptions"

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
}
