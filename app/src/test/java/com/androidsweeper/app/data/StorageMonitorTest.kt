package com.androidsweeper.app.data

import android.os.Environment
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowStatFs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StorageMonitorTest {

    @Test
    fun observeStorageEmitsLiveUpdatesAndReflectsStatChanges() = runBlocking {
        val dataPath = Environment.getDataDirectory().path
        // 4096 bytes/block default in Robolectric ShadowStatFs -> 200,000 blocks free of 1,000,000
        ShadowStatFs.registerStats(dataPath, 1_000_000, 200_000, 200_000)

        val monitor = StorageMonitor()
        val firstBatch = monitor.observeStorage(intervalMs = 40L).take(3).toList()

        assertEquals(3, firstBatch.size)
        firstBatch.forEach { info ->
            assertTrue("Expected positive totalBytes", info.totalBytes > 0L)
            assertTrue("Expected positive freeBytes", info.freeBytes > 0L)
            assertEquals(info.totalBytes, info.freeBytes + info.usedBytes)
        }
        assertTrue(firstBatch[1].timestampMs >= firstBatch[0].timestampMs)
        assertTrue(firstBatch[2].timestampMs >= firstBatch[1].timestampMs)

        // Simulate space freed after uninstall and confirm snapshot reflects new capacity
        ShadowStatFs.registerStats(dataPath, 1_000_000, 450_000, 450_000)
        val after = monitor.snapshot()
        assertTrue(after.freeBytes > firstBatch.last().freeBytes)
    }
}
