package com.soglia.app.core.time

import android.os.SystemClock
import java.time.ZoneId

interface ClockProvider {
    fun nowEpochMs(): Long
    fun elapsedRealtimeMs(): Long
    fun zoneId(): ZoneId
}

class SystemClockProvider : ClockProvider {
    override fun nowEpochMs(): Long = System.currentTimeMillis()
    override fun elapsedRealtimeMs(): Long = SystemClock.elapsedRealtime()
    override fun zoneId(): ZoneId = ZoneId.systemDefault()
}
