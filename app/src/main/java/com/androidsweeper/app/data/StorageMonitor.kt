package com.androidsweeper.app.data

import android.os.Environment
import android.os.StatFs
import com.androidsweeper.app.model.StorageInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive

class StorageMonitor {

    fun snapshot(): StorageInfo {
        return runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = stat.totalBytes.coerceAtLeast(1L)
            val free = stat.availableBytes.coerceIn(0L, total)
            val used = (total - free).coerceAtLeast(0L)
            val usedFraction = (used.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f)
            val freeFraction = (1f - usedFraction).coerceIn(0f, 1f)
            StorageInfo(
                freeBytes = free,
                totalBytes = total,
                usedBytes = used,
                usedFraction = usedFraction,
                freeFraction = freeFraction,
                timestampMs = System.currentTimeMillis()
            )
        }.getOrDefault(StorageInfo())
    }

    fun observeStorage(intervalMs: Long = 1000L): Flow<StorageInfo> = flow {
        while (currentCoroutineContext().isActive) {
            emit(snapshot())
            delay(intervalMs)
        }
    }.flowOn(Dispatchers.IO)
}
