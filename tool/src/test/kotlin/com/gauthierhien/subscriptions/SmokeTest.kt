package com.gauthierhien.subscriptions

import kotlin.test.Test
import kotlin.test.assertEquals

class SmokeTest {
    @Test
    fun dataDirIsOneSegment() {
        assertEquals(false, SubscriptionsEntryPoint.DATA_DIR.contains('/'))
    }
}
