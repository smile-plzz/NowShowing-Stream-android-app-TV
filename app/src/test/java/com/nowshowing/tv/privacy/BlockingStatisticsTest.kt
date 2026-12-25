package com.nowshowing.tv.privacy

import android.app.Application
import android.os.Looper
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class BlockingStatisticsTest {
    @Test
    fun aBurstOfBlockedRequestsIsCountedAtOnceAndSavedShortlyAfter() {
        val context = RuntimeEnvironment.getApplication()
        val stats = BlockingStatistics(context)
        repeat(100) { stats.recordTrackerBlocked() }
        stats.recordThreatBlocked()
        assertEquals(101, stats.totalBlocked)
        assertEquals(0, BlockingStatistics(context).totalBlocked)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(3))
        assertEquals(101, BlockingStatistics(context).totalBlocked)
    }
}
